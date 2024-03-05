create TABLE border
(
    uuid         UUID NOT NULL,
    terc_code    CHAR(7) NOT NULL,
    geometry     TEXT    NOT NULL,

    CONSTRAINT "border_pk" PRIMARY KEY (uuid)
);

create UNIQUE INDEX border_terc_code_idx ON border (terc_code);

