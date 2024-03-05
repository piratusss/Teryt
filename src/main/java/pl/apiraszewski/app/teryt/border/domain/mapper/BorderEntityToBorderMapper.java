package pl.apiraszewski.app.teryt.border.domain.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.border.domain.model.Border;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BorderEntityToBorderMapper {


    Border mapBorderEntityToBorder(BorderEntity border);

    List<Border> mapBorderEntityToBorder(List<BorderEntity> border);


}
