(function () {
  'use strict';

  const TEXTS = {
    pl: {
      intro: 'Sprawdza polskie adresy, pokazuje jednostki i ich granice oraz odpowiada na pytania. Dane pochodzą z GUS i GUGiK.',
      language: 'English', address: 'Adres', unit: 'Jednostka', point: 'Mapa', ranking: 'Ranking', ai: 'Asystent',
      addressLabel: 'Adres do sprawdzenia', check: 'Sprawdź', unitLabel: 'Gmina, powiat, miejscowość lub ulica', noMatches: 'Nic nie pasuje. Wpisz początek nazwy.',
      pointHelp: 'Kliknij miejsce na mapie, żeby zobaczyć gminę i najbliższe adresy, albo wybierz przykład.',
      level: 'Szczebel', metric: 'Miara', order: 'Kolejność', show: 'Pokaż ranking', aiLabel: 'Pytanie o jednostki, miejscowości, ulice, kody pocztowe lub adres', ask: 'Zapytaj',
      VOIVODESHIP: 'województwa', DISTRICT: 'powiaty', COMMUNE: 'gminy', POPULATION: 'ludność', AREA: 'powierzchnia', DENSITY: 'gęstość zaludnienia',
      true: 'od największej', false: 'od najmniejszej', loading: 'Wczytuję…', thinking: 'Model lokalny szuka odpowiedzi. Zwykle trwa to 5–30 sekund.',
      yes: 'Budynek istnieje', yesText: 'Ten numer jest w urzędowym rejestrze adresów.', no: 'Nie ma takiego budynku', noText: 'Ulica i miejscowość są znane, ale rejestr nie ma tego numeru.',
      unknown: 'Nie sprawdzono', unknownText: 'Nie wszystkie części adresu udało się rozpoznać albo brakuje danych, więc nie wiadomo, czy budynek istnieje.',
      commune: 'Gmina', district: 'Powiat', voivodeship: 'Województwo', terc: 'Kod TERC', simc: 'Kod SIMC', ulic: 'Kod ULIC', coordinates: 'Współrzędne',
      population: 'Ludność', area: 'Powierzchnia', nearest: 'Najbliższe adresy', noAddresses: 'W tej okolicy nie ma adresów.', outside: 'Ten punkt leży poza granicami Polski.',
      former: 'To nieaktualny kod.', replacedBy: 'Zastąpiły go:', replaced: 'Ta jednostka zastąpiła:', uncertain: 'prawdopodobnie', year: 'Rok', since: 'od', until: 'do', names: 'Nazwa i typ w czasie',
      unitColumn: 'Jednostka', valuePOPULATION: 'Ludność', valueAREA: 'km²', valueDENSITY: 'os./km²', tools: 'Użyte narzędzia',
      live: 'Na żywo', recorded: 'Nagrane', copy: 'Kopiuj curl', copied: 'Skopiowano', recordedOnly: 'API jest teraz wyłączone. Działają przykłady z nagranymi odpowiedziami.',
      unavailable: 'API nie odpowiada. Spróbuj ponownie za chwilę.', notFound: 'Nie ma takiej jednostki.', wait: 'Za dużo zapytań. Spróbuj ponownie za {s} s.', busy: 'Asystent jest teraz niedostępny. Pozostałe zakładki działają.', failed: 'Zapytanie nie powiodło się (kod {s}).',
      howTitle: 'Jak to działa', howText: 'Aplikacja w Javie 25 i Spring Boot 4 trzyma rejestry TERYT, granice i 8,6 mln adresów w PostgreSQL z PostGIS. Każda odpowiedź na tej stronie pochodzi z publicznego API, a pasek pod mapą pokazuje dokładne zapytanie.',
      dataTitle: 'Skąd są dane', dataset: 'Zbiór', source: 'Źródło', state: 'Stan na', records: 'Rekordy',
      footer: 'Dane: GUS (TERYT, Bank Danych Lokalnych), GUGiK (PRG, PRNG), Eurostat. Mapa: OpenStreetMap.',
      decisions: [
        ['Model nie pisze zapytań SQL', 'Asystent wybiera z piętnastu gotowych narzędzi, więc nie sięgnie po nic innego w bazie.', '001-tool-calling-vs-text-to-sql.md'],
        ['Zmyślony kod nie przejdzie', 'Każdy kod TERC, SIMC, ULIC i kod pocztowy w odpowiedzi musi pochodzić z bazy. Inaczej odpowiedź jest blokowana.', '003-zero-hallucination-guardrails.md'],
        ['„Nie wiem” to też odpowiedź', 'Gdy adresu nie dało się sprawdzić, API zwraca null, a nie „nie istnieje”.', '009-prg-address-import.md'],
        ['Historia zamiast nadpisywania', 'Rejestry pamiętają każdą zmianę, więc stary kod prowadzi do nowej jednostki.', '010-data-synchronisation.md']]
    },
    en: {
      intro: 'Checks Polish addresses, shows administrative units with their borders and answers questions. Data comes from Statistics Poland and GUGiK.',
      language: 'Polski', address: 'Address', unit: 'Unit', point: 'Map', ranking: 'Ranking', ai: 'Assistant',
      addressLabel: 'Address to check', check: 'Check', unitLabel: 'Commune, district, locality or street', noMatches: 'Nothing matches. Type the beginning of a name.',
      pointHelp: 'Click a place on the map to see its commune and the nearest addresses, or choose an example.',
      level: 'Level', metric: 'Measure', order: 'Order', show: 'Show ranking', aiLabel: 'Question about units, localities, streets, postal codes or an address', ask: 'Ask',
      VOIVODESHIP: 'voivodeships', DISTRICT: 'districts', COMMUNE: 'communes', POPULATION: 'population', AREA: 'area', DENSITY: 'population density',
      true: 'largest first', false: 'smallest first', loading: 'Loading…', thinking: 'The local model is looking for an answer. It usually takes 5–30 seconds.',
      yes: 'The building exists', yesText: 'The official address register has this number.', no: 'There is no such building', noText: 'The street and town are known, but the register does not have this number.',
      unknown: 'Not checked', unknownText: 'Some parts of the address were not recognised or data is missing, so it is not known whether the building exists.',
      commune: 'Commune', district: 'District', voivodeship: 'Voivodeship', terc: 'TERC code', simc: 'SIMC code', ulic: 'ULIC code', coordinates: 'Coordinates',
      population: 'Population', area: 'Area', nearest: 'Nearest addresses', noAddresses: 'There are no addresses nearby.', outside: 'This point is outside Poland.',
      former: 'This code is no longer used.', replacedBy: 'Replaced by:', replaced: 'This unit replaced:', uncertain: 'probably', year: 'Year', since: 'since', until: 'until', names: 'Name and type over time',
      unitColumn: 'Unit', valuePOPULATION: 'Population', valueAREA: 'km²', valueDENSITY: 'per km²', tools: 'Tools used',
      live: 'Live', recorded: 'Recorded', copy: 'Copy curl', copied: 'Copied', recordedOnly: 'The API is off now. The examples show recorded answers.',
      unavailable: 'The API does not respond. Try again in a moment.', notFound: 'There is no such unit.', wait: 'Too many requests. Try again in {s} s.', busy: 'The assistant is not available now. The other tabs work.', failed: 'The request failed (code {s}).',
      howTitle: 'How it works', howText: 'A Java 25 and Spring Boot 4 application keeps the TERYT registers, borders and 8.6 million addresses in PostgreSQL with PostGIS. Every answer on this page comes from the public API, and the bar below the map shows the exact request.',
      dataTitle: 'Where the data comes from', dataset: 'Data set', source: 'Source', state: 'As of', records: 'Records',
      footer: 'Data: Statistics Poland (TERYT, Local Data Bank), GUGiK (PRG, PRNG), Eurostat. Map: OpenStreetMap.',
      decisions: [
        ['The model writes no SQL', 'The assistant chooses from fifteen ready tools, so it cannot reach anything else in the database.', '001-tool-calling-vs-text-to-sql.md'],
        ['Made-up codes are stopped', 'Every TERC, SIMC, ULIC and postal code in an answer has to come from the database. Otherwise the answer is blocked.', '003-zero-hallucination-guardrails.md'],
        ['“Not known” is an answer too', 'When an address could not be checked, the API returns null instead of “does not exist”.', '009-prg-address-import.md'],
        ['History instead of overwriting', 'The registers remember every change, so an old code leads to the new unit.', '010-data-synchronisation.md']]
    }
  };
  const ADR_URL = 'https://github.com/piratusss/Teryt/blob/master/docs/adr/';
  const TABS = ['address', 'unit', 'point', 'ranking', 'ai'];
  const EXAMPLES = JSON.parse(document.getElementById('examples').textContent);
  const API = document.querySelector('meta[name=api-base]').content.replace(/\/$/, '');
  const LIVE_CHECK_MS = 3000;
  // Longer than the check of the API, because without the recordings a slow connection would show an empty page
  const RECORDINGS_TIMEOUT_MS = 15000;
  const RANKING_LIMIT = 15;

  const byId = (id) => document.getElementById(id);
  const result = byId('result');
  const controls = byId('controls');
  let language = (navigator.language || 'pl').startsWith('pl') ? 'pl' : 'en';
  let tab = 'address';
  let current = '';
  let live = false;
  let recordings = null;
  let shown = null;
  let run = 0;

  const t = (key, value) => String(TEXTS[language][key] ?? key).replace('{s}', value);
  const number = (value, digits = 0) => value == null ? '–' : value.toLocaleString(language === 'pl' ? 'pl-PL' : 'en-GB', {maximumFractionDigits: digits});

  /** Creates an element; strings are always added as text, so nothing from the API is read as HTML. */
  function el(name, attributes, ...children) {
    const node = document.createElement(name);
    Object.entries(attributes || {}).forEach(([key, value]) => {
      if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
      else if (value === true) node.setAttribute(key, '');
      else if (value !== false && value != null) node.setAttribute(key, value);
    });
    node.append(...children.flat().filter((child) => child != null && child !== false));
    return node;
  }

  // ---- map ----
  const map = L.map('map').setView([52.07, 19.48], 6);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 18, attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
  }).addTo(map);
  const layer = L.featureGroup().addTo(map);
  map.on('click', (event) => {
    if (live) open('point', event.latlng.lat.toFixed(5) + ',' + event.latlng.lng.toFixed(5));
  });

  function pin(latitude, longitude, main, label) {
    const marker = L.circleMarker([latitude, longitude], main
      ? {radius: 9, color: '#fff', weight: 3, fillColor: '#1a3f8f', fillOpacity: 1}
      : {radius: 6, color: '#1a3f8f', weight: 2, fillColor: '#f3c63c', fillOpacity: 1});
    if (label) marker.bindTooltip(document.createTextNode(label).textContent.replace(/[<>&]/g, ' '));
    return marker.addTo(layer);
  }

  async function drawBorder(code, id) {
    const answer = await call('GET', '/v1/border/' + code + '?simplify=0.005', null, true).catch(() => null);
    if (id !== run || !answer || !answer.body || !answer.body.geometry) return;
    L.geoJSON(answer.body.geometry, {interactive: false, style: {color: '#1a3f8f', weight: 3, fillColor: '#1a3f8f', fillOpacity: .1}}).addTo(layer).bringToBack();
  }

  function fit(maxZoom) {
    if (layer.getLayers().length) map.fitBounds(layer.getBounds(), {padding: [30, 30], maxZoom: maxZoom || 13});
  }

  // ---- API ----
  class ApiError extends Error {
    constructor(status, retryAfter) { super('HTTP ' + status); this.status = status; this.retryAfter = retryAfter; }
  }

  async function call(method, path, body, quiet) {
    const key = method + ' ' + path + (body ? ' ' + JSON.stringify(body) : '');
    const record = recordings && recordings.answers[key];
    // Ready questions to the assistant are always recorded, so that visitors do not wait for the same answers
    if (record && (!live || path === '/api/ai/query')) {
      const answer = {...record, recorded: true};
      if (!quiet) showRequest(method, path, body, answer);
      if (answer.status >= 400) throw new ApiError(answer.status);
      return answer;
    }
    if (!live) throw new ApiError(0);
    const started = performance.now();
    const response = await fetch(API + path, body
      ? {method, headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)} : {method}).catch(() => { throw new ApiError(0); });
    const answer = {status: response.status, ms: Math.round(performance.now() - started), body: await response.json().catch(() => null)};
    if (!quiet) showRequest(method, path, body, answer);
    if (!response.ok) throw new ApiError(response.status, response.headers.get('Retry-After'));
    return answer;
  }

  function showRequest(method, path, body, answer) {
    shown = {method, path, body, answer};
    renderRequest();
  }

  function renderRequest() {
    byId('copyCurl').textContent = t('copy');
    if (!shown) return;
    const {method, path, answer} = shown;
    const mode = byId('mode');
    mode.hidden = false;
    mode.className = answer.recorded ? 'mode recorded' : 'mode';
    mode.textContent = answer.recorded ? t('recorded') + ' ' + recordings.recordedAt : t('live');
    byId('path').textContent = method + ' ' + decodeURIComponent(path);
    byId('outcome').textContent = answer.status + ', ' + number(answer.ms) + ' ms';
    byId('json').textContent = JSON.stringify(answer.body, null, 2);
    byId('showJson').hidden = byId('copyCurl').hidden = false;
  }

  function messageOf(error) {
    if (!(error instanceof ApiError)) { console.error(error); return t('unavailable'); }
    if (error.status === 0) return t(live ? 'unavailable' : 'recordedOnly');
    if (error.status === 404) return t('notFound');
    if (error.status === 429) return t('wait', error.retryAfter || 60);
    if (error.status === 503) return t('busy');
    return t('failed', error.status);
  }

  // ---- views ----
  const facts = (rows) => el('dl', {class: 'facts'}, rows.filter(([, value]) => value != null && value !== '')
    .flatMap(([name, value]) => [el('dt', {}, t(name)), el('dd', {}, value)]));
  const unitLink = (code, name) => el('button', {type: 'button', class: 'link', onclick: () => open('unit', code)}, name);
  const canOpenUnit = (code) => live || EXAMPLES.unit.includes(code);
  const unitName = (code, name) => canOpenUnit(code) ? unitLink(code, name) : name;

  const views = {
    async address(value, id) {
      const {body} = await call('POST', '/v1/verify-address/parse', {rawAddress: value});
      if (id !== run) return;
      const state = body.buildingExists === true ? 'yes' : body.buildingExists === false ? 'no' : 'unknown';
      const street = body.streetName ? [body.streetType, body.streetName].filter(Boolean).join(' ') : '';
      result.replaceChildren(
        body.cityName ? el('div', {class: state === 'yes' ? 'plate' : 'plate unsure'},
          el('span', {class: 'street'}, street || body.cityName),
          el('span', {class: 'number'}, body.houseNumber || '–'),
          el('span', {class: 'city'}, [body.postalCode, body.cityName].filter(Boolean).join(' '))) : '',
        el('div', {class: 'status ' + state}, el('strong', {}, t(state)), t(state + 'Text')),
        facts([['commune', body.commune], ['district', body.district], ['voivodeship', (body.voivodeship || '').toLowerCase()],
          ['terc', body.tercCode && unitName(body.tercCode, body.tercCode)], ['simc', body.simcCode], ['ulic', body.ulicCode],
          ['coordinates', body.latitude && body.latitude.toFixed(5) + ', ' + body.longitude.toFixed(5)]]));
      if (body.latitude) pin(body.latitude, body.longitude, true);
      if (body.tercCode) await drawBorder(body.tercCode, id);
      if (id !== run) return;
      if (body.latitude) map.setView([body.latitude, body.longitude], 13); else fit();
    },

    async unit(code, id) {
      const [history, population, statistics] = await Promise.all([
        call('GET', '/v1/history/terc/' + code),
        call('GET', '/v1/terc/' + code + '/population', null, true).catch(() => null),
        call('GET', '/v1/terc/' + code + '/statistics', null, true).catch(() => null)]);
      if (id !== run) return;
      const unit = history.body;
      const last = unit.versions[unit.versions.length - 1];
      const years = population ? population.body.years : [];
      const chosen = years.filter((item, index) => index === 0 || index === years.length - 1 || item.year % 5 === 0);
      const related = (units) => el('ul', {}, units.map((item) => el('li', {}, unitName(item.tercCode, item.name + ', ' + item.type + ' (' + item.tercCode + ')'),
        item.certain ? null : ' ' + t('uncertain'))));
      result.replaceChildren(
        el('h2', {class: 'title'}, last.name),
        el('p', {class: 'hint'}, last.type + ', TERC ' + unit.code),
        unit.current ? '' : el('div', {class: 'status unknown', style: 'margin-top:14px'}, el('strong', {}, t('former')),
          unit.successors.length ? [t('replacedBy'), related(unit.successors)] : null),
        unit.predecessors.length ? el('div', {}, el('h3', {class: 'section'}, t('replaced')), related(unit.predecessors)) : '',
        statistics ? el('div', {style: 'margin-top:14px'}, facts([['population', number(statistics.body.population)], ['area', number(statistics.body.areaKm2, 2) + ' km²']])) : '',
        unit.versions.length > 1 ? el('div', {}, el('h3', {class: 'section'}, t('names')), el('ul', {}, unit.versions.map((version) =>
          el('li', {}, version.name + ', ' + version.type + ' (' + t('since') + ' ' + version.yearFrom + (version.yearTo ? ' ' + t('until') + ' ' + version.yearTo : '') + ')')))) : '',
        chosen.length ? el('table', {}, el('thead', {}, el('tr', {}, el('th', {scope: 'col'}, t('year')), el('th', {scope: 'col', class: 'right'}, t('population')))),
          el('tbody', {}, chosen.map((item) => el('tr', {}, el('td', {}, String(item.year)), el('td', {class: 'right'}, number(item.population)))))) : '');
      const drawn = unit.current ? unit.code : unit.successors.length ? unit.successors[0].tercCode : null;
      if (drawn) await drawBorder(drawn, id);
      if (id === run) fit();
    },

    async point(value, id) {
      const [latitude, longitude] = value.split(',').map(Number);
      pin(latitude, longitude, true);
      const {body} = await call('GET', '/v1/address/reverse?lat=' + latitude + '&lon=' + longitude + '&limit=8');
      if (id !== run) return;
      if (!body.commune) { result.replaceChildren(el('p', {}, t('outside'))); return; }
      result.replaceChildren(
        el('h2', {class: 'title'}, body.commune.name),
        el('p', {class: 'hint'}, body.commune.type),
        el('div', {style: 'margin-top:14px'}, facts([['district', body.commune.district], ['voivodeship', body.commune.voivodeship],
          ['terc', unitName(body.commune.tercCode, body.commune.tercCode)], ['coordinates', latitude + ', ' + longitude]])),
        el('h3', {class: 'section'}, t('nearest')),
        body.addresses.length ? el('table', {}, el('tbody', {}, body.addresses.map((address) => el('tr', {},
          el('td', {}, [address.streetName || address.cityName, address.houseNumber].join(' ')), el('td', {}, address.postalCode || ''),
          el('td', {class: 'right'}, number(address.distanceM) + ' m'))))) : el('p', {class: 'hint'}, t(body.addressesChecked ? 'noAddresses' : 'unknown')));
      body.addresses.forEach((address) => pin(address.latitude, address.longitude, false, address.houseNumber));
      fit(17);
      await drawBorder(body.commune.tercCode, id);
    },

    async ranking(value, id) {
      const [level, metric, descending] = value.split(',');
      const {body} = await call('GET', '/v1/terc/ranking?level=' + level + '&metric=' + metric + '&descending=' + descending + '&limit=' + RANKING_LIMIT);
      if (id !== run) return;
      const valueOf = (unit) => metric === 'POPULATION' ? number(unit.population) : metric === 'AREA' ? number(unit.areaKm2) : number(unit.populationPerKm2);
      result.replaceChildren(el('table', {}, el('thead', {}, el('tr', {}, el('th', {scope: 'col'}, ''), el('th', {scope: 'col'}, t('unitColumn')), el('th', {scope: 'col', class: 'right'}, t('value' + metric)))),
        el('tbody', {}, body.units.map((unit) => el('tr', {}, el('td', {class: 'right'}, String(unit.position)),
          el('td', {}, unitName(unit.tercCode, unit.name), level === 'VOIVODESHIP' ? null : el('small', {class: 'hint'}, ' ' + unit.voivodeship)),
          el('td', {class: 'right'}, valueOf(unit)))))));
      await Promise.all(body.units.slice(0, 5).map((unit) => drawBorder(unit.tercCode, id)));
      if (id === run) fit();
    },

    async ai(question, id) {
      result.replaceChildren(el('p', {class: 'hint'}, t('thinking')));
      const {body} = await call('POST', '/api/ai/query', {question});
      if (id !== run) return;
      result.replaceChildren(
        el('div', {class: 'answer'}, body.answer.split(/\*\*(.+?)\*\*/g).map((part, index) => index % 2 ? el('strong', {}, part) : part)),
        body.usedTools.length ? facts([['tools', body.usedTools.join(', ')]]) : '');
      await Promise.all((body.referencedTercCodes || []).slice(0, 10).map((code) => drawBorder(code, id)));
      if (id === run) fit();
    }
  };

  const labelOf = {
    address: (value) => value, ai: (value) => value,
    unit: (value) => ({1261011: 'Kraków', '0218032': '0218032', '0265011': 'Wałbrzych', 16: 'opolskie'})[value] || value,
    point: (value) => ({'52.2297,21.0122': 'Warszawa', '50.0617,19.9373': 'Kraków', '54.3520,18.6466': 'Gdańsk'})[value] || value,
    ranking: (value) => { const [level, metric, descending] = value.split(','); return t(level) + ', ' + t(metric) + ', ' + t(descending); }
  };

  function renderControls() {
    const examples = el('div', {class: 'examples'}, EXAMPLES[tab].map((value) =>
      el('button', {type: 'button', class: 'link', onclick: () => open(tab, value)}, labelOf[tab](value))));
    const notice = live ? '' : el('p', {class: 'hint', style: 'margin-bottom:12px'}, t('recordedOnly'));

    if (tab === 'address' || tab === 'ai') {
      const input = el('input', {id: 'field', name: 'value', value: current, required: true, maxlength: tab === 'ai' ? 500 : 250, autocomplete: 'off', disabled: !live});
      controls.replaceChildren(notice, el('label', {for: 'field'}, t(tab + 'Label')), el('form', {onsubmit: (event) => {
        event.preventDefault();
        if (input.value.trim()) open(tab, input.value.trim());
      }}, input, el('button', {class: 'primary', disabled: !live}, t(tab === 'ai' ? 'ask' : 'check'))), examples);
    } else if (tab === 'unit') {
      const list = el('div', {class: 'suggestions', id: 'suggestions'});
      let timer;
      let request = 0;
      const input = el('input', {id: 'field', type: 'search', autocomplete: 'off', disabled: !live, oninput: () => {
        clearTimeout(timer);
        const query = input.value.trim();
        const id = ++request;
        if (query.length < 2) { list.replaceChildren(); return; }
        timer = setTimeout(async () => {
          const answer = await call('GET', '/v1/search/autocomplete?q=' + encodeURIComponent(query) + '&limit=8').catch((error) => ({error}));
          if (id !== request || !list.isConnected) return;
          list.replaceChildren(...(answer.error ? [el('p', {class: 'hint'}, messageOf(answer.error))] : answer.body.length ? answer.body.map((item) =>
            el('button', {type: 'button', onclick: () => open('unit', item.tercCode)}, item.label.trim(), el('small', {}, item.sublabel))) : [el('p', {class: 'hint'}, t('noMatches'))]));
        }, 250);
      }});
      controls.replaceChildren(notice, el('label', {for: 'field'}, t('unitLabel')), input, list, examples);
    } else if (tab === 'ranking') {
      const chosen = (current || EXAMPLES.ranking[0]).split(',');
      const select = (name, index, values) => el('div', {}, el('label', {for: name}, t(name)),
        el('select', {id: name, disabled: !live}, values.map((value) => el('option', {value, selected: chosen[index] === value}, t(value)))));
      controls.replaceChildren(notice, el('form', {style: 'display:block', onsubmit: (event) => {
        event.preventDefault();
        open('ranking', ['level', 'metric', 'order'].map((name) => byId(name).value).join(','));
      }}, el('div', {class: 'fields'}, select('level', 0, ['VOIVODESHIP', 'DISTRICT', 'COMMUNE']), select('metric', 1, ['POPULATION', 'AREA', 'DENSITY']),
        select('order', 2, ['true', 'false'])), el('button', {class: 'primary', disabled: !live}, t('show'))), examples);
    } else {
      controls.replaceChildren(notice, el('p', {}, t('pointHelp')), examples);
    }
  }

  function renderPage() {
    document.documentElement.lang = language;
    document.querySelectorAll('[data-t]').forEach((node) => { node.textContent = t(node.dataset.t); });
    byId('language').textContent = t('language');
    byId('tabs').replaceChildren(...TABS.map((name, index) => el('button', {
      type: 'button', role: 'tab', id: 'tab-' + name, 'aria-controls': 'panel', 'aria-selected': String(name === tab), tabindex: name === tab ? 0 : -1,
      onclick: () => open(name, EXAMPLES[name][0]),
      onkeydown: (event) => {
        const step = {ArrowRight: 1, ArrowLeft: -1}[event.key];
        if (!step) return;
        const next = TABS[(index + step + TABS.length) % TABS.length];
        open(next, EXAMPLES[next][0]);
        byId('tab-' + next).focus();
      }
    }, t(name))));
    byId('panel').setAttribute('aria-labelledby', 'tab-' + tab);
    byId('decisions').replaceChildren(...TEXTS[language].decisions.map(([title, text, file]) => el('div', {},
      el('h3', {}, el('a', {href: ADR_URL + file}, title)), el('p', {}, text))));
    renderControls();
    renderRequest();
  }

  async function renderDatasets() {
    const answer = await call('GET', '/v1/datasets', null, true).catch(() => null);
    if (!answer) return;
    byId('datasets').replaceChildren(el('table', {}, el('thead', {}, el('tr', {}, el('th', {scope: 'col'}, t('dataset')), el('th', {scope: 'col'}, t('source')),
      el('th', {scope: 'col'}, t('state')), el('th', {scope: 'col', class: 'right'}, t('records')))),
      el('tbody', {}, answer.body.map((item) => el('tr', {}, el('td', {}, item.name), el('td', {}, el('a', {href: /^https:/.test(item.sourceUrl) ? item.sourceUrl : null}, item.source)),
        el('td', {}, item.sourceDate || '–'), el('td', {class: 'right'}, number(item.records)))))));
  }

  /** Shows a tab with a value and stores both in the address, so that the result can be sent as a link. */
  async function open(name, value, keepAddress) {
    const id = ++run;
    tab = name;
    current = value;
    if (!keepAddress) history.pushState(null, '', '#' + name + '=' + encodeURIComponent(value));
    renderPage();
    layer.clearLayers();
    result.replaceChildren(el('p', {class: 'hint'}, t('loading')));
    try {
      await views[name](value, id);
    } catch (error) {
      if (id === run) result.replaceChildren(el('div', {class: 'status unknown'}, messageOf(error)));
    }
  }

  function openFromAddress() {
    const [name, value] = location.hash.slice(1).split('=');
    let decoded = '';
    try { decoded = decodeURIComponent(value || ''); } catch (error) { /* a broken link opens the first example */ }
    const known = TABS.includes(name);
    open(known ? name : 'address', known && decoded ? decoded : EXAMPLES[known ? name : 'address'][0], true);
  }

  byId('language').addEventListener('click', () => { language = language === 'pl' ? 'en' : 'pl'; if (current) open(tab, current, true); renderDatasets(); });
  byId('showJson').addEventListener('click', (event) => {
    byId('json').hidden = !byId('json').hidden;
    event.currentTarget.setAttribute('aria-expanded', String(!byId('json').hidden));
  });
  byId('copyCurl').addEventListener('click', async () => {
    const {method, path, body} = shown;
    const quote = (text) => "'" + text.replace(/'/g, "'\\''") + "'";
    const address = (API || location.origin) + path;
    await navigator.clipboard.writeText('curl ' + quote(address) + (body ? ' -X ' + method + " -H 'Content-Type: application/json' -d " + quote(JSON.stringify(body)) : ''));
    byId('copyCurl').textContent = t('copied');
  });

  async function loadRecordings() {
    const response = await fetch('demo-recordings.json', {signal: AbortSignal.timeout(RECORDINGS_TIMEOUT_MS)});
    if (!response.ok) throw new ApiError(response.status);
    return response.json();
  }

  (async function start() {
    const [isLive, recorded] = await Promise.all([
      fetch(API + '/v1/datasets', {signal: AbortSignal.timeout(LIVE_CHECK_MS)}).then((response) => response.ok).catch(() => false),
      loadRecordings().catch(() => loadRecordings()).catch(() => null)]);
    live = isLive;
    recordings = recorded;
    byId('swagger').href = (API ? API + '/' : '') + 'swagger-ui.html';
    byId('swagger').hidden = !live;
    window.addEventListener('popstate', openFromAddress);
    openFromAddress();
    renderDatasets();
  })();
})();
