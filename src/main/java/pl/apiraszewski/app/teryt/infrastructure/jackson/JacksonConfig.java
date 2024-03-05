package pl.apiraszewski.app.teryt.infrastructure.jackson;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.Version;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleDeserializers;
import com.fasterxml.jackson.databind.module.SimpleSerializers;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pl.apiraszewski.app.teryt.infrastructure.jackson.converter.ValueObjectSerializer;
import pl.apiraszewski.app.teryt.infrastructure.jackson.converter.ValueObjectDeserializer;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.util.function.Function;

@Configuration
public class JacksonConfig {

    @Bean
    public ObjectMapper jacksonObjectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.registerModule(new ValueObjectCustomModule());

        return objectMapper;
    }

    private class ValueObjectCustomModule extends com.fasterxml.jackson.databind.Module {

        @Override
        public void setupModule(SetupContext context) {
            Type[] types = new Type[]{
                    new Type<>(TercCode.class, TercCode::toString, TercCode::new),

            };
            SimpleSerializers serializers = new SimpleSerializers();
            SimpleDeserializers deserializers = new SimpleDeserializers();

            for (Type type : types) {
                serializers.addSerializer(new ValueObjectSerializer<>(type.clazz, type.serialize));
                deserializers.addDeserializer(type.clazz, new ValueObjectDeserializer<>(type.clazz, type.deserialize));

            }
        }

        @AllArgsConstructor
        class Type<T> {
            Class<T> clazz;
            Function<T, Object> serialize;
            Function<String, T> deserialize;
        }

        @Override
        public String getModuleName() {
            return "ValueObjectCustomModule";
        }

        @Override
        public Version version() {
            return new Version(0, 0, 0, null, null, null);
        }
    }
}
