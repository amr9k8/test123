package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Map;

public interface TypeDefinition {
   TypeDefinition.TYPE getType();

   Map<String, Property> getProperties();

   Map<Integer, Component> getComponents();

   void setParsedComponentValue(Component var1, ParsedObject var2);

   ParsedObject getParsedComponentValue(Component var1);

   default void setValidatedComponentValue(Component component, Object value) {
   }

   default Object getValidatedComponentValue(Component component) {
      return null;
   }

   default Object getProperty(Property property) {
      return null;
   }

   default DataFormat getData(FormatFactory formatFactory) {
      return null;
   }

   public static enum TYPE {
      COLLECTION("collection"),
      MAP("map"),
      ARRAY("array"),
      JSONOBJECT("jsonobject"),
      JSONARRAY("jsonarray"),
      PROPERTIES("properties"),
      RULESET("ruleset"),
      KEY_VALUE_PAIR_SET("key_value_pair_set"),
      INDEX_VALUE_PAIR_SET("index_value_pair_set"),
      RULE_COMPONENT_SET("rule_component_set"),
      BLOB("blob"),
      STRING("string"),
      CHAR("char"),
      BOOLEAN("boolean"),
      SHORT("short"),
      INT("int"),
      LONG("long"),
      FLOAT("float"),
      DOUBLE("double"),
      BIGINT("biginteger"),
      IP("ip"),
      INDEX_VALUE_PAIR("index_value_pair", "com.zoho.waf.core.type.def.IndexValuePairDefinition$INDEX_VALUE_PAIR_COMPONENT"),
      KEY_VALUE_PAIR("key_value_pair", "com.zoho.waf.core.type.def.KeyValuePairDefinition$KEY_VALUE_PAIR_COMPONENT"),
      HTTP_REQUEST("http_request", "com.zoho.waf.core.type.def.HttpRequestDefinition$HTTP_REQUEST_COMPONENT"),
      HTTP_RESPONSE("http_response", "com.zoho.waf.core.type.def.HttpResponseDefinition$HTTP_RESPONSE_COMPONENT"),
      DOMAIN("domain", "com.zoho.waf.core.type.def.DomainDefinition$DOMAIN_COMPONENT"),
      COUNTER("counter"),
      PHISHING("phishing"),
      FORM_DATA("form_data", "com.zoho.waf.core.type.def.FormDataDefinition$FORM_DATA_COMPONENT"),
      FILE("file", "com.zoho.waf.core.type.def.FileDefinition$FILE_COMPONENT"),
      UPLOADED_FILE("uploaded_file", "com.zoho.waf.core.type.def.UploadedFileDefinition$UPLOADED_FILE_COMPONENT"),
      DISK_FILE("disk_file", "com.zoho.waf.core.type.def.DiskFileDefinition$DISK_FILE_COMPONENT"),
      GEO_IP("geo_ip", "com.zoho.waf.core.type.def.GeoIPDefinition$GEO_IP_COMPONENT"),
      USERAGENT("useragent", "com.zoho.waf.core.type.def.UseragentDefinition$USERAGENT_COMPONENT"),
      GPS_COORDINATE("gps_coordinate", "com.zoho.waf.core.type.def.GPSCoordinateDefinition$GPS_COORDINATE_COMPONENT"),
      URL("url", "com.zoho.waf.core.type.def.UrlDefinition$URL_COMPONENTS"),
      CSV("csv"),
      ZLOGS_BASE("zlogs_base"),
      ZLOGS_ACCESS("zlogs_access", "com.zoho.waf.server.core.type.def.ZLogsAccessDefinition$ZLOGS_ACCESS_COMPONENT"),
      ZLOGS_SQUIDPROXY("zlogs_squidproxy"),
      ZLOGS_FORTITRAFFIC("zlogs_fortitraffic"),
      ZLOGS_DNSQUERY("zlogs_dnsquery"),
      API("api"),
      HTTP_API("http_api"),
      HTTP_API_COMPONENT("http_api_component"),
      RULE("rule"),
      VALUE_RULE("value_rule"),
      IP_RULE("ip_rule"),
      KEY_VALUE_PAIR_RULE("key_value_pair_rule"),
      RULE_SET("rule_set"),
      AUTHENTICATION("authentication"),
      AUTHORIZATION("authorization"),
      CSRF_PROTECTION("csrf_protection");

      private String name;
      private String componentClassName = null;

      private TYPE(String name) {
         this.name = name;
      }

      private TYPE(String name, String componentClass) {
         this.name = name;
         this.componentClassName = componentClass;
      }

      public String getName() {
         return this.name;
      }

      public String getComponentClassName() {
         return this.componentClassName;
      }

      // $VF: synthetic method
      private static TypeDefinition.TYPE[] $values() {
         return new TypeDefinition.TYPE[]{
            COLLECTION,
            MAP,
            ARRAY,
            JSONOBJECT,
            JSONARRAY,
            PROPERTIES,
            RULESET,
            KEY_VALUE_PAIR_SET,
            INDEX_VALUE_PAIR_SET,
            RULE_COMPONENT_SET,
            BLOB,
            STRING,
            CHAR,
            BOOLEAN,
            SHORT,
            INT,
            LONG,
            FLOAT,
            DOUBLE,
            BIGINT,
            IP,
            INDEX_VALUE_PAIR,
            KEY_VALUE_PAIR,
            HTTP_REQUEST,
            HTTP_RESPONSE,
            DOMAIN,
            COUNTER,
            PHISHING,
            FORM_DATA,
            FILE,
            UPLOADED_FILE,
            DISK_FILE,
            GEO_IP,
            USERAGENT,
            GPS_COORDINATE,
            URL,
            CSV,
            ZLOGS_BASE,
            ZLOGS_ACCESS,
            ZLOGS_SQUIDPROXY,
            ZLOGS_FORTITRAFFIC,
            ZLOGS_DNSQUERY,
            API,
            HTTP_API,
            HTTP_API_COMPONENT,
            RULE,
            VALUE_RULE,
            IP_RULE,
            KEY_VALUE_PAIR_RULE,
            RULE_SET,
            AUTHENTICATION,
            AUTHORIZATION,
            CSRF_PROTECTION
         };
      }
   }
}
