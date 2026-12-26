-- Street names of a post code are looked up by the street code alone (UlicRepository.findOneByEachCode).
CREATE INDEX idx_ulic_sym_ul ON ulic (sym_ul, year_from, year_to);
