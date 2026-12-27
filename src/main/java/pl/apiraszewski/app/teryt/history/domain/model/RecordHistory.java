package pl.apiraszewski.app.teryt.history.domain.model;

import java.util.List;

/**
 * All versions of a code, oldest first.
 *
 * @param current      whether the code is valid in the newest imported year
 * @param predecessors units that this TERC code replaced, empty in other registers
 * @param successors   units that replaced this TERC code, empty in other registers
 */
public record RecordHistory(
    Register register,
    String code,
    boolean current,
    List<RecordVersion> versions,
    List<RelatedUnit> predecessors,
    List<RelatedUnit> successors
) {
}
