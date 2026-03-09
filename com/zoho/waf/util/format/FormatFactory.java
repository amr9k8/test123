package com.zoho.waf.util.format;

import com.zoho.waf.util.xml.DOMParserAPI;
import java.util.HashMap;
import org.json.JSONObject;

public interface FormatFactory {
   FormatFactory JSON = resName -> {
      return new JSONDataFormat(new JSONObject());
   };
   FormatFactory MAP = resName -> {
      return new MapDataFormat(new HashMap<>());
   };
   FormatFactory XML = resourceName -> {
      return new XMLDataFormat(DOMParserAPI.getDocumentBuilder().newDocument(), resourceName);
   };

   DataFormat newInstance(String var1);

   default DataFormat newInstance() {
      return this.newInstance(null);
   }
}
