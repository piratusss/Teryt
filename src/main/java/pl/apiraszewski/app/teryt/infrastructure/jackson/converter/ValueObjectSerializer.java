package pl.apiraszewski.app.teryt.infrastructure.jackson.converter;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.function.Function;

public class ValueObjectSerializer<T> extends StdSerializer<T> {
 
	private transient final Function<T, Object> valueExtractor;
 
	public ValueObjectSerializer(Class vc, Function<T, Object> valueExtractor) {
		super(vc);
		this.valueExtractor = valueExtractor;
	}
 
	@Override
	public void serialize(T value, JsonGenerator gen, SerializerProvider provider) throws IOException {
		Object applyValue = valueExtractor.apply(value);
		if (applyValue instanceof BigDecimal) {
			gen.writeNumber((BigDecimal) applyValue);
		} else {
			gen.writeString((String) applyValue);
		}
	}
 
}
