create TABLE country (

    code         varchar(6)    NOT NULL,
    alpha2  varchar(7)    NOT NULL,
    alpha3     varchar(7)   NOT  NULL,
    country_english    varchar(200)  NOT   NULL,
    country_polish    varchar(200)  NOT  NULL


);
alter table country add PRIMARY KEY (code);
create unique index country_polish_idx on country (country_polish);
