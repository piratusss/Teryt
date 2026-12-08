FROM postgis/postgis:16-3.7

RUN set -eux; \
    apt-get update; \
    apt-get install -y --no-install-recommends postgresql-16-pgvector; \
    rm -rf /var/lib/apt/lists/*; \
    if ! grep -q '^trusted' /usr/share/postgresql/16/extension/vector.control; then \
        echo 'trusted = true' >> /usr/share/postgresql/16/extension/vector.control; \
    fi
