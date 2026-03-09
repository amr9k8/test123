package com.zoho.waf.core.event;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import org.json.JSONArray;

public class WAFHttpRequestEvent extends WAFOrgEvent {
   private static final String EVENT_NAME = "HTTP_REQUEST_EVENT";
   protected String uri;
   protected String method;
   protected String remoteIP;
   protected int status = -1;
   protected JSONArray params = null;
   protected JSONArray requestHeaderMap = null;
   protected JSONArray responseHeaderMap = null;
   protected String referrer;
   protected String userAgent;

   public WAFHttpRequestEvent() {
      super(WAFOrgEvent.EVENT_TYPE.HTTP_REQUEST, "HTTP_REQUEST_EVENT");
   }

   protected WAFHttpRequestEvent(WAFOrgEvent.EVENT_TYPE type, String name) {
      super(type, name);
   }

   public WAFHttpRequestEvent(DataFormat data) throws IOException {
      super(data);
      this.uri = data.getString(EventConstant.EventField.REQUEST_URI.getName());
      this.method = data.getString(EventConstant.EventField.METHOD.getName());
      this.remoteIP = data.getString(EventConstant.EventField.REMOTE_IP.getName());
      this.params = this.getEventFieldAsJSONArray(data, EventConstant.EventField.PARAMS);
      this.requestHeaderMap = this.getEventFieldAsJSONArray(data, EventConstant.EventField.REQUEST_HEADERS);
      this.responseHeaderMap = this.getEventFieldAsJSONArray(data, EventConstant.EventField.RESPONSE_HEADERS);
      this.status = (Integer)data.get(EventConstant.EventField.STATUS.getName());
      this.referrer = data.getString(EventConstant.EventField.REFERER.getName());
      this.userAgent = data.getString(EventConstant.EventField.USER_AGENT.getName());
   }

   private JSONArray getEventFieldAsJSONArray(DataFormat data, EventConstant.EventField eventField) throws IOException {
      Object params = data.get(eventField.getName()) != null ? data.get(eventField.getName()) : null;
      if (params instanceof JSONArray) {
         return (JSONArray)params;
      } else {
         String paramsAsString = data.getString(eventField.getName());
         return paramsAsString != null ? JSONFactory.library().desJSONArray(paramsAsString) : null;
      }
   }

   public String getUri() {
      return this.uri;
   }

   public String getMethod() {
      return this.method;
   }

   public JSONArray getParameters() {
      return this.params;
   }

   public String getRemoteIP() {
      return this.remoteIP;
   }

   public String getReferrer() {
      return this.referrer;
   }

   public String getUserAgent() {
      return this.userAgent;
   }

   public int getStatus() {
      return this.status;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.uri != null) {
         ro.put(EventConstant.EventField.REQUEST_URI.getName(), this.uri);
      }

      if (this.method != null) {
         ro.put(EventConstant.EventField.METHOD.getName(), this.method);
      }

      if (this.params != null) {
         ro.put(EventConstant.EventField.PARAMS.getName(), this.params);
      }

      if (this.requestHeaderMap != null) {
         ro.put(EventConstant.EventField.REQUEST_HEADERS.getName(), this.requestHeaderMap);
      }

      if (this.responseHeaderMap != null) {
         ro.put(EventConstant.EventField.RESPONSE_HEADERS.getName(), this.responseHeaderMap);
      }

      if (this.remoteIP != null) {
         ro.put(EventConstant.EventField.REMOTE_IP.getName(), this.remoteIP);
      }

      if (this.referrer != null) {
         ro.put(EventConstant.EventField.REFERER.getName(), this.referrer);
      }

      if (this.userAgent != null) {
         ro.put(EventConstant.EventField.USER_AGENT.getName(), this.userAgent);
      }

      if (this.status != -1) {
         ro.put(EventConstant.EventField.STATUS.getName(), this.status);
      }

      return ro;
   }

   @Override
   public void resolveAttackType() {
   }
}
