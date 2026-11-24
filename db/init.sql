create user teryt with encrypted password 'teryt';

create database teryt owner teryt;
GRANT ALL PRIVILEGES ON DATABASE teryt TO teryt;

\connect teryt

GRANT ALL ON SCHEMA public TO teryt;

