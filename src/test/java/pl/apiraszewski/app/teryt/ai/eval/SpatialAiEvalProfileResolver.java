package pl.apiraszewski.app.teryt.ai.eval;

import org.springframework.test.context.ActiveProfilesResolver;

/**
 * Resolves the active Spring profile(s) for {@link SpatialAiEvalTestIT} from
 * {@code -Dspring.profiles.active} or {@code SPRING_PROFILES_ACTIVE}, defaulting to {@code local}.
 */
public class SpatialAiEvalProfileResolver implements ActiveProfilesResolver {

  @Override
  public String[] resolve(Class<?> testClass) {
    String sysProp = System.getProperty("spring.profiles.active");
    if (sysProp != null && !sysProp.isBlank()) {
      return EvalEvaluator.parseProfiles(sysProp);
    }
    String envVar = System.getenv("SPRING_PROFILES_ACTIVE");
    if (envVar != null && !envVar.isBlank()) {
      return EvalEvaluator.parseProfiles(envVar);
    }
    return new String[]{"local"};
  }
}
