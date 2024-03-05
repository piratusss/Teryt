package pl.apiraszewski.app.teryt.infrastructure.jackson.converter;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;

import java.io.IOException;
import java.util.function.Function;

public class ValueObjectDeserializer<T> extends StdDeserializer<T> {

  private transient  final Function<String, T> constructor;

  public ValueObjectDeserializer(Class vc, Function<String, T> constructor) {
    super(vc);
    this.constructor = constructor;
  }

  @Override
  public T deserialize(JsonParser jsonParser, DeserializationContext ctx) throws IOException, JsonProcessingException {
    JsonNode node = jsonParser.getCodec().readTree(jsonParser);

    String value = node.asText();

    return constructor.apply(value);
  }

}
