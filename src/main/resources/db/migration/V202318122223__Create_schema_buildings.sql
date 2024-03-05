CREATE TABLE buildings (
                           teryt VARCHAR(7) NOT NULL,
                           voivodeship VARCHAR(2) NOT NULL,
                           district VARCHAR(2) NOT NULL,
                           community VARCHAR(2) NOT NULL,
                           simc VARCHAR(7) NOT NULL,
                           location VARCHAR(56) NOT NULL,
                           ulic VARCHAR(5),
                           street VARCHAR(205),
                           house_no VARCHAR(20) NOT NULL,
                           id SERIAL PRIMARY KEY
);

CREATE INDEX idx_simc ON buildings (simc);
CREATE INDEX idx_ulic ON buildings (ulic);
CREATE INDEX idx_teryt ON buildings (teryt);
CREATE INDEX idx_house_no ON buildings (house_no);