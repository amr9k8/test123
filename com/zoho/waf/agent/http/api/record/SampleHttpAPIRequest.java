package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import org.json.JSONArray;

public class SampleHttpAPIRequest {
   private static final String URI = "URI";
   private static final String NAME = "NAME";
   private static final String METHOD = "METHOD";
   private static final String REQUEST_CONTENT_TYPE = "REQUEST_CONTENT_TYPE";
   private static final String REQUEST_COMPONENTS = "REQUEST_COMPONENTS";
   private static final String RESPONSE = "RESPONSE";
   private static final int DEFAULT_INDEX = 0;
   private String uri;
   private String method;
   private String contentType;
   private String name;
   private Collection<SampleHttpAPIRequestComponent> requestComponentList;
   private SampleHttpAPIResponse response;

   public SampleHttpAPIRequest(String name, String uri, String method, String contentType) {
      this.name = name;
      this.uri = uri;
      this.method = method;
      this.contentType = contentType;
   }

   public void initRequestComponetData(Map<String, String[]> componets, String componetType) {
      for (String key : componets.keySet()) {
         String[] values = componets.get(key);
         if (values.length > 0) {
            SampleHttpAPIRequestComponent requestComponent = new SampleHttpAPIRequestComponent(key, values[0], componetType);
            if (this.requestComponentList == null) {
               this.requestComponentList = new ArrayList<>();
            }

            this.requestComponentList.add(requestComponent);
         }
      }
   }

   public void initResponse() {
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.requestComponentList != null && !this.requestComponentList.isEmpty()) {
         JSONArray requestComponetArr = new JSONArray();

         for (SampleHttpAPIRequestComponent component : this.requestComponentList) {
            requestComponetArr.put(component.getData(formatter).getOriginal());
         }

         data.put("REQUEST_COMPONENTS", requestComponetArr);
      }

      if (this.response != null) {
         data.put("RESPONSE", this.response.getData(formatter));
      }

      data.put("METHOD", this.method);
      data.put("NAME", this.name);
      data.put("URI", this.uri);
      if (this.contentType != null) {
         data.put("REQUEST_CONTENT_TYPE", this.contentType);
      }

      return data;
   }
}
