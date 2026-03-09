package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UrlDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.json.JSONArray;
import org.json.JSONObject;

public class Url implements UrlDefinition {
   protected Map<Component, ParsedObject> parsedComponents;
   private String url;
   private String scheme;
   private Domain domain;
   private int port;
   private String path;
   private Map<String, String[]> queryString;
   private String fragment;

   public Url(String url, String scheme, Domain domain) {
      this.url = url;
      this.scheme = scheme;
      this.domain = domain;
   }

   public Url(String url, String scheme, Domain domain, int port) {
      this(url, scheme, domain);
      this.port = port;
   }

   public Url(String url, String scheme, Domain domain, int port, String path) {
      this(url, scheme, domain, port);
      this.path = path;
   }

   public Url(String url, String scheme, Domain domain, int port, String path, Map<String, String[]> queryString) {
      this(url, scheme, domain, port, path);
      this.queryString = queryString;
   }

   public Url(String url, String scheme, Domain domain, int port, String path, Map<String, String[]> queryString, String fragment) {
      this(url, scheme, domain, port, path, queryString);
      this.fragment = fragment;
   }

   public Url(String scheme, Domain domain, int port, String path, Map<String, String[]> queryString, String fragment) {
      this.scheme = scheme;
      this.domain = domain;
      this.port = port;
      this.path = path;
      this.queryString = queryString;
      this.fragment = fragment;
   }

   @Override
   public Object getValue() {
      return this.url;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (this.parsedComponents == null) {
         this.parsedComponents = new HashMap<>();
      }

      this.parsedComponents.put(component, componentValue);
   }

   @Override
   public String getScheme() {
      return this.scheme;
   }

   @Override
   public Domain getDomain() {
      return this.domain;
   }

   @Override
   public int getPort() {
      return this.port;
   }

   @Override
   public String getPath() {
      return this.path;
   }

   @Override
   public Map<String, String[]> getQueryString() {
      return this.queryString;
   }

   @Override
   public String getFragment() {
      return this.fragment;
   }

   @Override
   public String[] getQueryString(String key) {
      return this.getQueryString() != null ? this.getQueryString().get(key) : null;
   }

   public JSONObject getJSONParam(Map<String, String[]> map) {
      JSONArray jsonArray = new JSONArray();
      JSONObject jsonObj = new JSONObject();

      for (Entry<String, String[]> entry : map.entrySet()) {
         JSONObject jsonObjVal = new JSONObject();
         jsonObjVal.put("KEY", entry.getKey());
         jsonObjVal.put("VALUE", entry.getValue());
         jsonArray.put(jsonObjVal);
      }

      jsonObj.put("ITEM", jsonArray);
      return jsonObj;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance(TypeDefinition.TYPE.URL.getName());
      dataFormat.put("TYPE", TypeDefinition.TYPE.URL.getName());
      dataFormat.put(UrlDefinition.URL_COMPONENTS.SCHEME.getName(), this.getScheme());
      dataFormat.put(UrlDefinition.URL_COMPONENTS.DOMAIN.getName(), this.getDomain().getValue());
      if (this.getPort() != 0) {
         dataFormat.put(UrlDefinition.URL_COMPONENTS.PORT.getName(), this.getPort());
      }

      dataFormat.put(UrlDefinition.URL_COMPONENTS.PATH.getName(), this.getPath());
      dataFormat.put(UrlDefinition.URL_COMPONENTS.FRAGMENT.getName(), this.getFragment());
      if (!this.getQueryString().isEmpty()) {
         dataFormat.put(UrlDefinition.URL_COMPONENTS.QUERY_STRING.getName(), this.getJSONParam(this.getQueryString()));
      }

      return dataFormat;
   }

   @Override
   public boolean isInternal() {
      return false;
   }

   @Override
   public boolean isTrusted() {
      return false;
   }

   @Override
   public boolean isMalicious() {
      return false;
   }

   @Override
   public String toString() {
      Object value = this.getValue();
      return value != null ? value.toString() : null;
   }

   public String getUrl() {
      return this.url;
   }
}
