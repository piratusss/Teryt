package pl.apiraszewski.app.teryt.terc.endpoint;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v2/terc")
@Tag(name = "Terc", description = "Terc V2 API")
public class TercV2Controller {

}
