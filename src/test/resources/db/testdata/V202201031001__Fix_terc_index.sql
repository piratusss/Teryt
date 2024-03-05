drop index terc_idx;

create UNIQUE INDEX terc_idx ON terc (code, year, voivodeship, district, community, category, name, type);

