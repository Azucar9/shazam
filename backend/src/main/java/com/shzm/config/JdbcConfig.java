package com.shzm.config;

import org.postgresql.util.PGobject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions;
import org.springframework.lang.NonNull;

import java.util.List;

@Configuration
public class JdbcConfig {

    @Bean
    public JdbcCustomConversions jdbcCustomConversions() {
        return new JdbcCustomConversions(List.of(
                PGobjectToStringConverter.INSTANCE
        ));
    }

    @ReadingConverter
    public enum PGobjectToStringConverter implements Converter<PGobject, String> {
        INSTANCE;

        @Override
        public String convert(@NonNull PGobject source) {
            return source.getValue();
        }
    }
}
