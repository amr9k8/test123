package com.adventnet.iam.security;

import java.util.LinkedList;
import java.util.List;
import org.w3c.dom.Element;

public class ResponseHeaderRule {
   private String headerName;
   private String headerValue;
   private String defaultValue;
   private String scope;
   private List<String> allowedServices;
   private List<ResponseHeaderRule> innerResponseHeaderList = new LinkedList<>();

   public ResponseHeaderRule(Element headerElement) {
      this.headerName = headerElement.getAttribute("name");
      this.headerValue = headerElement.getAttribute("value");
      this.defaultValue = headerElement.getAttribute("default-value");
      this.scope = headerElement.getAttribute("scope");
      String allowedServices = headerElement.getAttribute("allowed-services");
      if (SecurityUtil.isValid(allowedServices)) {
         this.allowedServices = SecurityUtil.getStringAsList(allowedServices, ",");
      }

      List<Element> innerResponseHeaderElements = null;
      List<Element> coheaderNodeList = RuleSetParser.getChildNodesByTagName(headerElement, "coheader");
      if (coheaderNodeList.size() > 0 && coheaderNodeList.get(0).getNodeType() == 1) {
         Element coheaderElement = coheaderNodeList.get(0);

         for (Element innerResponseHeaderElement : RuleSetParser.getChildNodesByTagName(coheaderElement, "header")) {
            ResponseHeaderRule innerResponseHeaderRule = new ResponseHeaderRule(innerResponseHeaderElement);
            this.innerResponseHeaderList.add(innerResponseHeaderRule);
         }
      }
   }

   public ResponseHeaderRule(String headerName, String headerValue) {
      this.headerName = headerName;
      this.headerValue = headerValue;
      this.defaultValue = "";
      this.scope = "";
   }

   public String getHeaderName() {
      return this.headerName.trim();
   }

   public void setHeaderName(String name) {
      this.headerName = name;
   }

   public String getHeaderValue() {
      return this.headerValue.trim();
   }

   public void setHeaderValue(String value) {
      this.headerValue = value;
   }

   public List<ResponseHeaderRule> getInnerResponseHeaderList() {
      return this.innerResponseHeaderList;
   }

   public String getDefaultValue() {
      return this.defaultValue;
   }

   public String getScope() {
      return this.scope;
   }

   public List<String> getAllowedServices() {
      return this.allowedServices;
   }
}
