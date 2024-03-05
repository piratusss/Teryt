create TABLE post_code(

    post_code         varchar(6)    NOT NULL,
    terc_code  varchar(7)    NOT NULL,
    simc_code     varchar(7)    NULL,
    ulic_code    varchar(7)    NULL,
    year     smallint         NULL

);
--alter table post_code add PRIMARY KEY (post_code, terc_code, simc_code, ulic_code, year);
--create unique index post_code_idx on post_code (post_code, terc_code, simc_code, ulic_code, year);
