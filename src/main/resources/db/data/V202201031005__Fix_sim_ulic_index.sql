drop index simc_idx;

create UNIQUE INDEX simc_idx ON simc (code, voivodeship, district, community, category, rm, mz, symbol, symbol_pod,  year);
drop index ulic_idx;

create UNIQUE INDEX ulic_idx ON ulic (code,voivodeship, district, community, category, sym, sym_ul, year);

create index ulic_code_idx
    on ulic (code);

create index ulic_year_idx
    on ulic (year);

create index ulic_code_year_idx
    on ulic (code, year);

create index simc_code_idx
    on simc (code);

create index simc_year_idx
    on simc (year);

create index simc_code_year_idx
    on simc (code, year);
