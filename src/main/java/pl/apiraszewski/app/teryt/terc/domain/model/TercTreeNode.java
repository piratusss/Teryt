package pl.apiraszewski.app.teryt.terc.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.TercLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * Hierarchical tree node representing territorial units (Voivodeship -> District -> Commune).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TercTreeNode {
  private String code;
  private String name;
  private TercLevel level;
  private String category;
  @Builder.Default
  private List<TercTreeNode> children = new ArrayList<>();
}
