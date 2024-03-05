update post_code set year = 2021;
create index post_code_year_idx
    on post_code (year);
--alter table post_code add PRIMARY KEY (post_code, terc_code, simc_code, ulic_code, year);
create unique index post_code_unique_idx on post_code (post_code, terc_code, simc_code, ulic_code, year);
create index post_code_idx on post_code (post_code, year);
