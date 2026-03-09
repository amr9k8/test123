package com.zoho.waf.core.parser;

import com.zoho.waf.core.type.def.GeoIPDefinition;

public abstract class GeoIPParser implements Parser {
   protected String ipAddress;

   public GeoIPParser(String ipAddress) {
      this.ipAddress = ipAddress;
   }

   public abstract GeoIPDefinition getGeoIP();
}
