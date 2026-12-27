-- The first import of countries also loaded the header of its CSV file as a country.
DELETE FROM country WHERE code = 'numeri' AND alpha2 = 'alpha2';
