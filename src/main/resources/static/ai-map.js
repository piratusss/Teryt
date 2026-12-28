(function () {
  'use strict';

  const POLAND_CENTER = [52.0693, 19.4803];
  const POLAND_ZOOM = 6;
  const BORDER_SIMPLIFY = 0.005;
  const OUTPUT_GUARDRAIL_SIGNATURE = 'odpowiedź została zablokowana przez system weryfikacji danych TERC';
  const UNIT_COLORS = [
    '#2563eb', // Indigo-Blue (primary unit)
    '#0d9488', // Teal
    '#d97706', // Amber
    '#7c3aed', // Violet
    '#e11d48', // Rose
    '#059669', // Emerald
    '#0284c7', // Sky
    '#c026d3'  // Fuchsia
  ];

  // DOM elements
  const messagesContainer = document.getElementById('messagesContainer');
  const welcomeCard = document.getElementById('welcomeCard');
  const chatForm = document.getElementById('chatForm');
  const questionInput = document.getElementById('questionInput');
  const charCount = document.getElementById('charCount');
  const sendBtn = document.getElementById('sendBtn');
  const sendBtnSpinner = document.getElementById('sendBtnSpinner');
  const sendBtnText = document.getElementById('sendBtnText');
  const clearChatBtn = document.getElementById('clearChatBtn');
  const exampleChips = document.querySelectorAll('.example-chip');
  const mapSpinner = document.getElementById('mapSpinner');
  const mapStatusText = document.getElementById('mapStatusText');
  const fitBoundsBtn = document.getElementById('fitBoundsBtn');
  const resetMapBtn = document.getElementById('resetMapBtn');

  // State
  let isQueryInFlight = false;
  let borderRenderToken = 0;
  const borderCache = new Map(); // tercCode -> BorderResponse JSON
  const statisticsCache = new Map();

  // Initialize Leaflet Map centered on Poland
  const map = L.map('map', {
    center: POLAND_CENTER,
    zoom: POLAND_ZOOM,
    zoomControl: true
  });

  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 18,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> | Dane: GUS, GUGiK'
  }).addTo(map);

  const bordersLayerGroup = L.featureGroup().addTo(map);
  const markersLayerGroup = L.layerGroup().addTo(map);
  const markerByTercCode = new Map();

  // Utility: safe HTML escaping
  function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  // Utility: safe HTML with "**bold**" from the model shown as bold text; escaping comes first
  function answerTextToHtml(text) {
    return escapeHtml(text || '').replace(/\*\*(?=\S)([^*\n]+?)(?<=\S)\*\*/g, '<strong>$1</strong>');
  }

  // Utility: highlight verified 7-digit TERC codes in answer text as clickable chips
  function formatAnswerHtml(text, referencedCodes) {
    const escaped = answerTextToHtml(text);
    if (!Array.isArray(referencedCodes) || referencedCodes.length === 0) {
      return escaped;
    }
    const allowed = new Set(referencedCodes);
    return escaped.replace(/(?<!\d)(\d{7})(?!\d)/g, (match) => {
      if (allowed.has(match)) {
        return `<button type="button" class="terc-inline-code" data-focus-terc="${match}" title="Pokaż jednostkę ${match} na mapie">${match}</button>`;
      }
      return match;
    });
  }

  function setLoadingState(loading) {
    isQueryInFlight = loading;
    sendBtn.disabled = loading;
    questionInput.disabled = loading;
    sendBtnSpinner.classList.toggle('hidden', !loading);
    sendBtnText.textContent = loading ? 'Przetwarzam...' : 'Wyślij';
    exampleChips.forEach((chip) => {
      chip.disabled = loading;
    });
  }

  function setMapStatus(text, loading = false, showFitButton = false) {
    mapStatusText.textContent = text;
    mapSpinner.classList.toggle('hidden', !loading);
    fitBoundsBtn.classList.toggle('hidden', !showFitButton);
  }

  function scrollToBottom() {
    messagesContainer.scrollTop = messagesContainer.scrollHeight;
  }

  function hideWelcomeIfPresent() {
    if (welcomeCard && !welcomeCard.classList.contains('hidden')) {
      welcomeCard.classList.add('hidden');
    }
  }

  function appendUserMessage(text) {
    hideWelcomeIfPresent();
    const row = document.createElement('div');
    row.className = 'message-row user';
    const bubble = document.createElement('div');
    bubble.className = 'bubble';
    bubble.textContent = text;
    row.appendChild(bubble);
    messagesContainer.appendChild(row);
    scrollToBottom();
  }

  function appendLoadingIndicator() {
    const row = document.createElement('div');
    row.className = 'message-row assistant';
    row.innerHTML = `
      <div class="loading-bubble">
        <span class="spinner" aria-hidden="true"></span>
        <span>Analizuję zapytanie w rejestrze TERC i PostGIS...</span>
      </div>
    `;
    messagesContainer.appendChild(row);
    scrollToBottom();
    return row;
  }

  function isOutputGuardrailBlocked(data) {
    const answer = (data && data.answer) ? String(data.answer) : '';
    return answer.includes(OUTPUT_GUARDRAIL_SIGNATURE);
  }

  function appendAssistantMessage(data) {
    const row = document.createElement('div');
    row.className = 'message-row assistant';

    const blocked = isOutputGuardrailBlocked(data);
    const referencedCodes = Array.isArray(data.referencedTercCodes) ? data.referencedTercCodes : [];
    const usedTools = Array.isArray(data.usedTools) ? data.usedTools : [];

    const bubble = document.createElement('div');
    bubble.className = blocked ? 'bubble guardrail-blocked' : 'bubble';

    if (blocked) {
      bubble.innerHTML = `
        <div class="alert-header">&#9888;&#65039; Output Guardrail · Zero-Hallucination</div>
        <div class="answer-text">${escapeHtml(data.answer)}</div>
      `;
    } else {
      bubble.innerHTML = `<div class="answer-text">${formatAnswerHtml(data.answer, referencedCodes)}</div>`;
    }

    // Metadata badges
    const badges = document.createElement('div');
    badges.className = 'meta-badges';

    const fastBadge = document.createElement('span');
    fastBadge.className = data.fastPath ? 'badge active-fast' : 'badge';
    fastBadge.textContent = `fastPath: ${Boolean(data.fastPath)}`;
    badges.appendChild(fastBadge);

    const cachedBadge = document.createElement('span');
    cachedBadge.className = data.cached ? 'badge active-cache' : 'badge';
    cachedBadge.textContent = `cached: ${Boolean(data.cached)}`;
    badges.appendChild(cachedBadge);

    const latencyBadge = document.createElement('span');
    latencyBadge.className = 'badge';
    const latencyVal = Number.isFinite(data.latencyMs) ? data.latencyMs : 0;
    latencyBadge.textContent = `latencyMs: ${latencyVal} ms`;
    badges.appendChild(latencyBadge);

    const toolsBadge = document.createElement('span');
    toolsBadge.className = 'badge tools';
    toolsBadge.textContent = `usedTools: ${usedTools.length > 0 ? usedTools.join(', ') : 'brak'}`;
    badges.appendChild(toolsBadge);

    if (blocked) {
      const guardBadge = document.createElement('span');
      guardBadge.className = 'badge guardrail';
      guardBadge.textContent = 'guardrail: zablokowano';
      badges.appendChild(guardBadge);
    } else if (referencedCodes.length > 0) {
      const mapBtn = document.createElement('button');
      mapBtn.type = 'button';
      mapBtn.className = 'badge map-action';
      mapBtn.textContent = `Mapa: ${referencedCodes.length} ${polishUnitPlural(referencedCodes.length)}`;
      mapBtn.title = `Pokaż na mapie: ${referencedCodes.join(', ')}`;
      mapBtn.addEventListener('click', () => {
        renderTercCodesOnMap(referencedCodes);
      });
      badges.appendChild(mapBtn);
    }

    // Delegate clicks on inline 7-digit TERC codes
    bubble.addEventListener('click', (event) => {
      const btn = event.target.closest('[data-focus-terc]');
      if (!btn) return;
      const code = btn.getAttribute('data-focus-terc');
      focusUnitOnMap(code, referencedCodes);
    });

    row.appendChild(bubble);
    row.appendChild(badges);
    messagesContainer.appendChild(row);
    scrollToBottom();
  }

  function appendErrorMessage({ type, title, message, retryAfterSeconds }) {
    const row = document.createElement('div');
    row.className = 'message-row error';

    const bubble = document.createElement('div');
    bubble.className = `bubble ${type}`;

    const headerHtml = `<div class="alert-header">${escapeHtml(title)}</div>`;
    const msgHtml = `<div class="answer-text">${escapeHtml(message)}</div>`;

    bubble.innerHTML = headerHtml + msgHtml;

    if (type === 'error-429' && Number.isFinite(retryAfterSeconds) && retryAfterSeconds > 0) {
      const countdownEl = document.createElement('div');
      countdownEl.style.marginTop = '8px';
      countdownEl.style.fontWeight = '600';
      countdownEl.style.fontSize = '12.5px';
      let remaining = Math.ceil(retryAfterSeconds);
      countdownEl.textContent = `Retry-After: spróbuj ponownie za ${remaining} s.`;
      bubble.appendChild(countdownEl);

      const intervalId = window.setInterval(() => {
        remaining -= 1;
        if (remaining <= 0) {
          window.clearInterval(intervalId);
          countdownEl.textContent = 'Limit odświeżony — możesz wysłać kolejne zapytanie.';
        } else {
          countdownEl.textContent = `Retry-After: spróbuj ponownie za ${remaining} s.`;
        }
      }, 1000);
    }

    row.appendChild(bubble);
    messagesContainer.appendChild(row);
    scrollToBottom();
  }

  function polishUnitPlural(count) {
    if (count === 1) return 'jednostka';
    const mod10 = count % 10;
    const mod100 = count % 100;
    if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
      return 'jednostki';
    }
    return 'jednostek';
  }

  async function fetchBorderForCode(tercCode) {
    if (borderCache.has(tercCode)) {
      return borderCache.get(tercCode);
    }
    const url = `/v1/border/${encodeURIComponent(tercCode)}?simplify=${BORDER_SIMPLIFY}`;
    const response = await fetch(url, {
      headers: { 'Accept': 'application/json' }
    });
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`);
    }
    const data = await response.json();
    if (!data || !data.geometry) {
      throw new Error('Brak geometrii GeoJSON');
    }
    borderCache.set(tercCode, data);
    return data;
  }

  function clearMapLayers(resetView = false) {
    bordersLayerGroup.clearLayers();
    markersLayerGroup.clearLayers();
    markerByTercCode.clear();
    if (resetView) {
      map.setView(POLAND_CENTER, POLAND_ZOOM, { animate: true });
    }
    setMapStatus('Polska · Brak zaznaczonych jednostek', false, false);
  }

  // Area and population are an extra: a failed request only leaves them out of the popup
  async function fetchStatistics(tercCode) {
    if (!statisticsCache.has(tercCode)) {
      const response = await fetch(`/v1/terc/${encodeURIComponent(tercCode)}/statistics`, {
        headers: { 'Accept': 'application/json' }
      });
      if (!response.ok && response.status !== 404) {
        throw new Error(`HTTP ${response.status}`);
      }
      statisticsCache.set(tercCode, response.ok ? await response.json() : null);
    }
    return statisticsCache.get(tercCode);
  }

  function bindUnitPopup(target, properties, code) {
    target.bindPopup(buildPopupHtml(properties, code));
    target.on('popupopen', async (event) => {
      try {
        event.popup.setContent(buildPopupHtml(properties, code, await fetchStatistics(code)));
      } catch (_) {
        // the popup already shows the basic data
      }
    });
  }

  function buildPopupHtml(properties, fallbackCode, statistics = null) {
    const name = properties.tercName || `Jednostka ${fallbackCode}`;
    const code = properties.tercCode || fallbackCode;
    const parts = [];
    if (properties.tercVoiName) {
      parts.push(`Województwo: <strong>${escapeHtml(properties.tercVoiName)}</strong>`);
    }
    if (properties.tercDisName) {
      parts.push(`Powiat: <strong>${escapeHtml(properties.tercDisName)}</strong>`);
    }
    if (properties.centroid && Number.isFinite(properties.centroid.lat) && Number.isFinite(properties.centroid.lon)) {
      parts.push(`Centroid: ${properties.centroid.lat.toFixed(5)}, ${properties.centroid.lon.toFixed(5)}`);
    }
    if (statistics && Number.isFinite(statistics.areaKm2)) {
      parts.push(`Powierzchnia: <strong>${statistics.areaKm2.toLocaleString('pl-PL')} km²</strong>`);
    }
    if (statistics && Number.isFinite(statistics.population)) {
      parts.push(`Ludność: <strong>${statistics.population.toLocaleString('pl-PL')}</strong>`);
    }
    return `
      <div class="popup-title">${escapeHtml(name)}</div>
      <div class="popup-code">TERC: ${escapeHtml(code)}</div>
      ${parts.length > 0 ? `<div class="popup-meta">${parts.join('<br/>')}</div>` : ''}
    `;
  }

  async function renderTercCodesOnMap(rawCodes) {
    const token = ++borderRenderToken;
    const uniqueCodes = Array.from(new Set((rawCodes || []).filter((c) => /^\d{7}$/.test(c))));

    bordersLayerGroup.clearLayers();
    markersLayerGroup.clearLayers();
    markerByTercCode.clear();

    if (uniqueCodes.length === 0) {
      setMapStatus('Polska · Brak jednostek do wyświetlenia', false, false);
      return;
    }

    setMapStatus(`Pobieranie granic (${uniqueCodes.length})...`, true, false);

    const results = await Promise.allSettled(
      uniqueCodes.map((code) => fetchBorderForCode(code).then((border) => ({ code, border })))
    );

    // Ignore stale async renders if a newer query already started
    if (token !== borderRenderToken) {
      return;
    }

    let renderedCount = 0;
    let failedCount = 0;

    results.forEach((result, idx) => {
      if (result.status !== 'fulfilled') {
        failedCount += 1;
        return;
      }

      const { code, border } = result.value;
      const color = UNIT_COLORS[idx % UNIT_COLORS.length];
      const props = border.properties || {};
      const feature = {
        type: 'Feature',
        geometry: border.geometry,
        properties: props
      };

      const baseStyle = {
        color: color,
        weight: idx === 0 ? 3 : 2.2,
        opacity: 0.95,
        fillColor: color,
        fillOpacity: idx === 0 ? 0.28 : 0.18
      };

      const geoJsonLayer = L.geoJSON(feature, {
        style: () => baseStyle,
        onEachFeature: (_feat, layer) => {
          bindUnitPopup(layer, props, code);
          layer.on('mouseover', () => {
            layer.setStyle({ weight: 4, fillOpacity: 0.4 });
            if (layer.bringToFront) layer.bringToFront();
          });
          layer.on('mouseout', () => {
            layer.setStyle(baseStyle);
          });
        }
      });

      geoJsonLayer.addTo(bordersLayerGroup);

      // Add marker on centroid (fallback to polygon bounds center)
      let markerLatLng = null;
      if (props.centroid && Number.isFinite(props.centroid.lat) && Number.isFinite(props.centroid.lon)) {
        markerLatLng = [props.centroid.lat, props.centroid.lon];
      } else {
        const bounds = geoJsonLayer.getBounds();
        if (bounds && bounds.isValid()) {
          const center = bounds.getCenter();
          markerLatLng = [center.lat, center.lng];
        }
      }

      if (markerLatLng) {
        const markerIcon = L.divIcon({
          className: '',
          html: `<div class="centroid-pin" style="background:${color};"></div>`,
          iconSize: [16, 16],
          iconAnchor: [8, 8],
          popupAnchor: [0, -10]
        });

        const marker = L.marker(markerLatLng, { icon: markerIcon }).addTo(markersLayerGroup);
        bindUnitPopup(marker, props, code);

        markerByTercCode.set(code, { marker, layer: geoJsonLayer });
      }

      renderedCount += 1;
    });

    if (renderedCount > 0) {
      const bounds = bordersLayerGroup.getBounds();
      if (bounds && bounds.isValid()) {
        map.fitBounds(bounds, { padding: [48, 48], maxZoom: 12 });
      }

      // Open popup automatically when a single unit is displayed
      if (renderedCount === 1) {
        const firstEntry = markerByTercCode.values().next().value;
        if (firstEntry && firstEntry.marker) {
          firstEntry.marker.openPopup();
        }
      }

      const missingNote = failedCount > 0 ? ` (brak geometrii: ${failedCount})` : '';
      setMapStatus(
        `Wyświetlono ${renderedCount} ${polishUnitPlural(renderedCount)}${missingNote}`,
        false,
        true
      );
    } else {
      setMapStatus('Brak dostępnych granic GeoJSON dla wskazanych kodów TERC', false, false);
    }
  }

  async function focusUnitOnMap(code, allCodesInMessage) {
    if (!markerByTercCode.has(code)) {
      await renderTercCodesOnMap(allCodesInMessage && allCodesInMessage.length > 0 ? allCodesInMessage : [code]);
    }
    const entry = markerByTercCode.get(code);
    if (entry) {
      const bounds = entry.layer.getBounds();
      if (bounds && bounds.isValid()) {
        map.fitBounds(bounds, { padding: [64, 64], maxZoom: 12 });
      }
      entry.marker.openPopup();
    }
  }

  async function submitQuery(rawQuestion) {
    const question = rawQuestion.trim();
    if (!question || isQueryInFlight) {
      return;
    }

    appendUserMessage(question);
    questionInput.value = '';
    updateCharCounter();
    autoResizeTextarea();
    setLoadingState(true);
    const loadingRow = appendLoadingIndicator();

    try {
      const response = await fetch('/api/ai/query', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Accept': 'application/json'
        },
        body: JSON.stringify({ question })
      });

      loadingRow.remove();

      if (response.ok) {
        const data = await response.json();
        appendAssistantMessage(data);

        const codes = Array.isArray(data.referencedTercCodes) ? data.referencedTercCodes : [];
        if (codes.length > 0 && !isOutputGuardrailBlocked(data)) {
          renderTercCodesOnMap(codes);
        } else if (isOutputGuardrailBlocked(data)) {
          clearMapLayers(false);
          setMapStatus('Odpowiedź zablokowana przez Output Guardrail', false, false);
        }
        return;
      }

      // Parse structured ErrorResponse from AppExceptionHandler
      let errorPayload = null;
      try {
        errorPayload = await response.json();
      } catch (_) {
        errorPayload = null;
      }
      const serverMessage = errorPayload && errorPayload.message ? errorPayload.message : null;

      if (response.status === 400) {
        appendErrorMessage({
          type: 'error-400',
          title: '400 · Input Guardrail',
          message: serverMessage || 'Zapytanie zostało odrzucone przez filtr bezpieczeństwa wejścia (puste, ponad 500 znaków lub niedozwolona instrukcja).'
        });
      } else if (response.status === 429) {
        const retryHeader = response.headers.get('Retry-After');
        const retrySeconds = retryHeader ? Number.parseInt(retryHeader, 10) : Number.NaN;
        appendErrorMessage({
          type: 'error-429',
          title: '429 · Przekroczono limit zapytań (Rate Limit)',
          message: serverMessage || 'Zbyt wiele zapytań w krótkim czasie. Odczekaj chwilę przed wysłaniem kolejnego zapytania.',
          retryAfterSeconds: Number.isFinite(retrySeconds) ? retrySeconds : null
        });
      } else {
        appendErrorMessage({
          type: 'error-generic',
          title: `Błąd serwera (HTTP ${response.status})`,
          message: serverMessage || 'Wystąpił nieoczekiwany błąd podczas przetwarzania zapytania.'
        });
      }
    } catch (err) {
      loadingRow.remove();
      appendErrorMessage({
        type: 'error-generic',
        title: 'Błąd połączenia',
        message: 'Nie udało się połączyć z serwerem TERYT Spatial AI. Sprawdź czy aplikacja jest uruchomiona.'
      });
    } finally {
      setLoadingState(false);
      questionInput.focus();
    }
  }

  function updateCharCounter() {
    const len = questionInput.value.length;
    charCount.textContent = `${len} / 500`;
    charCount.classList.toggle('warn', len > 500);
  }

  function autoResizeTextarea() {
    questionInput.style.height = 'auto';
    questionInput.style.height = `${Math.min(questionInput.scrollHeight, 120)}px`;
  }

  // Event bindings
  chatForm.addEventListener('submit', (event) => {
    event.preventDefault();
    submitQuery(questionInput.value);
  });

  questionInput.addEventListener('input', () => {
    updateCharCounter();
    autoResizeTextarea();
  });

  questionInput.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      submitQuery(questionInput.value);
    }
  });

  exampleChips.forEach((chip) => {
    chip.addEventListener('click', () => {
      const query = chip.getAttribute('data-query');
      if (query) {
        submitQuery(query);
      }
    });
  });

  clearChatBtn.addEventListener('click', () => {
    Array.from(messagesContainer.children).forEach((child) => {
      if (child !== welcomeCard) {
        child.remove();
      }
    });
    if (welcomeCard) {
      welcomeCard.classList.remove('hidden');
    }
    clearMapLayers(true);
    questionInput.focus();
  });

  fitBoundsBtn.addEventListener('click', () => {
    const bounds = bordersLayerGroup.getBounds();
    if (bounds && bounds.isValid()) {
      map.fitBounds(bounds, { padding: [48, 48], maxZoom: 12 });
    }
  });

  resetMapBtn.addEventListener('click', () => {
    clearMapLayers(true);
  });

  // Handle viewport resize cleanly
  window.addEventListener('resize', () => {
    map.invalidateSize();
  });
})();
