package com.zoho.waf.util;

import java.net.URI;
import java.net.URL;

public interface ObjectConverter<I, O> {
   ObjectConverter<String, String> STRING_CONVERTER = value -> {
      return value;
   };
   ObjectConverter<String, Boolean> BOOLEAN_CONVERTER = Boolean::parseBoolean;
   ObjectConverter<String, Integer> INTEGER_CONVERTER = Integer::parseInt;
   ObjectConverter<String, Long> LONG_CONVERTER = Long::parseLong;
   ObjectConverter<String, URI> URI_CONVERTER = URI::new;
   ObjectConverter<String, URL> URL_CONVERTER = URL::new;

   O convert(I var1) throws Exception;
}
