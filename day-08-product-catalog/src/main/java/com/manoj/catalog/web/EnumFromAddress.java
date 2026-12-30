package com.manoj.catalog.web;

import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;

/** Lets addresses say sort=price-low instead of sort=PRICE_LOW. An empty value means no choice. */
@SuppressWarnings("rawtypes")
class EnumFromAddress implements ConverterFactory<String, Enum> {

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Enum> Converter<String, T> getConverter(Class<T> type) {
        return text -> text.isBlank()
                ? null
                : (T) Enum.valueOf(type, text.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
