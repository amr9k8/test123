package com.zoho.waf.api.protection.attack;

import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Map;

public class HttpAPIAttack extends Attack {
   private static final String API_PROTOCOL = "PROTOCOL";
   private static final String URI = "URI";
   private static final String PATH = "PATH";
   private static final String METHOD = "METHOD";
   private static final String REMOTE_IP = "REMOTE_IP";
   private static final String REFERRER = "REFERRER";
   private static final String USER_AGENT = "USER_AGENT";
   private static final String COMPONENT_TYPE = "COMPONENT_TYPE";
   private static final String COMPONENT_NAME = "COMPONENT_NAME";
   private final APIDefinition.PROTOCOL protocol;
   private final String uri;
   private final String path;
   private final String method;
   private final String remoteIP;
   private final String referrer;
   private final String userAgent;
   private final HttpRequestDefinition.HTTP_REQUEST_COMPONENT componentType;
   private final String componentName;

   public HttpAPIAttack(AttackMeta attackMeta, String payload, HttpAPIDefinition inputHttpAPI, HttpRequestDefinition.HTTP_REQUEST_COMPONENT componentType) {
      this(attackMeta, payload, inputHttpAPI, componentType, null);
   }

   public HttpAPIAttack(
      AttackMeta attackMeta, String payload, HttpAPIDefinition inputHttpAPI, HttpRequestDefinition.HTTP_REQUEST_COMPONENT componentType, String componentName
   ) {
      super(attackMeta, payload);
      this.protocol = inputHttpAPI.getAPIProtocol();
      this.uri = inputHttpAPI.getURI();
      this.path = inputHttpAPI.getPath();
      this.method = inputHttpAPI.getMethod();
      this.remoteIP = inputHttpAPI.getRemoteAddr();
      String referrer = null;
      String userAgent = null;
      Map<String, String[]> headerMap = inputHttpAPI.getHeaderMap();
      if (headerMap != null) {
         String[] refererHeaderValues = headerMap.get("referer");
         if (refererHeaderValues != null && refererHeaderValues.length > 0) {
            referrer = refererHeaderValues[0];
         }

         String[] userAgentHeaderValues = headerMap.get("user-agent");
         if (userAgentHeaderValues != null && userAgentHeaderValues.length > 0) {
            userAgent = userAgentHeaderValues[0];
         }
      }

      this.referrer = referrer;
      this.userAgent = userAgent;
      this.componentType = componentType;
      this.componentName = componentName;
   }

   public HttpAPIAttack(DataFormat data) {
      super(data);
      String protocolAsString = data.getString("PROTOCOL");
      APIDefinition.PROTOCOL protocol = null;
      if (protocolAsString != null) {
         protocol = APIDefinition.PROTOCOL.valueOf(protocolAsString);
      }

      this.protocol = protocol;
      this.uri = data.getString("URI");
      this.path = data.getString("PATH");
      this.method = data.getString("METHOD");
      this.remoteIP = data.getString("REMOTE_IP");
      this.referrer = data.getString("REFERRER");
      this.userAgent = data.getString("USER_AGENT");
      this.componentType = HttpRequestDefinition.HTTP_REQUEST_COMPONENT.valueOf(data.getString("COMPONENT_TYPE"));
      this.componentName = data.getString("COMPONENT_NAME");
   }

   public APIDefinition.PROTOCOL getAPIProtocol() {
      return this.protocol;
   }

   public String getURI() {
      return this.uri;
   }

   public String getPath() {
      return this.path;
   }

   public String getMethod() {
      return this.method;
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

   public Component getComponentType() {
      return this.componentType;
   }

   public String getComponentName() {
      return this.componentName;
   }

   @Override
   public String getPayloadCarrier() {
      String payloadCarrier = this.getComponentType().getName();
      if (this.getComponentName() != null) {
         payloadCarrier = payloadCarrier + ":" + this.getComponentName();
      }

      return payloadCarrier;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getAPIProtocol() != null) {
         data.put("PROTOCOL", this.getAPIProtocol().name());
      }

      if (this.getURI() != null) {
         data.put("URI", this.getURI());
      }

      if (this.getPath() != null) {
         data.put("PATH", this.getPath());
      }

      if (this.getMethod() != null) {
         data.put("METHOD", this.getMethod());
      }

      if (this.getRemoteIP() != null) {
         data.put("REMOTE_IP", this.getRemoteIP());
      }

      if (this.getReferrer() != null) {
         data.put("REFERRER", this.getReferrer());
      }

      if (this.getUserAgent() != null) {
         data.put("USER_AGENT", this.getUserAgent());
      }

      if (this.getComponentType() != null) {
         data.put("COMPONENT_TYPE", this.componentType.name());
      }

      if (this.getComponentName() != null) {
         data.put("COMPONENT_NAME", this.getComponentName());
      }

      return data;
   }

   @Override
   public String toString() {
      return "Http API : "
         + this.getPath()
         + ", Method : "
         + this.getMethod()
         + ", Remote IP : "
         + this.getRemoteIP()
         + ", Payload Carrier Component Type: "
         + this.getComponentType()
         + " and Name: "
         + this.getComponentName();
   }
}
