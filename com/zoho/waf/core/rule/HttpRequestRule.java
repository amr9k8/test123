package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.regex.Pattern;

public class HttpRequestRule extends ValueRule {
   private static final String DEFAULT_FALLBACK_METHOD = "get";
   private String uri;
   private boolean pattern;
   private Pattern uriPattern;
   private String method;
   private Rule uriRule;
   private Rule domainRule;
   private Rule portRule;
   private Rule qsRule;
   private Rule methodRule;
   private Rule remoteIPRule;
   private Rule bodyRule;
   private Rule headerRule;
   private Rule responseRule;
   private Rule parameterRule;
   private Rule queryParameterRule;
   private Rule bodyParameterRule;
   private Rule cookieRule;
   private Rule fileRule;

   public HttpRequestRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public HttpRequestRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   public HttpRequestRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   @Override
   protected void initialize(DataFormat object) throws RuleException {
      super.initialize(object);
      this.uri = object.getString("URI");
      this.pattern = Boolean.parseBoolean(object.getString("PATTERN"));
      if (this.uri != null) {
         this.uriRule = new ValueRule(this.getRuleEngineManager(), this, null, this.uri);
      }

      this.method = object.getString("METHOD");
      if (this.method != null) {
         this.method = StringUtil.toLowerCase(this.method);
         this.methodRule = new ValueRule(this.getRuleEngineManager(), this, null, this.method);
      }
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);

      for (HttpRequestDefinition.HTTP_REQUEST_COMPONENT component : HttpRequestDefinition.HTTP_REQUEST_COMPONENT.values()) {
         switch (component) {
            case URI:
               this.uriRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI, object);
               break;
            case METHOD:
               this.methodRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD, object);
               break;
            case REMOTE_IP:
               this.remoteIPRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP, object);
               break;
            case QUERY_STRING:
               this.qsRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_STRING, object);
               break;
            case DOMAIN:
               this.domainRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN, object);
               break;
            case PORT:
               this.portRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT, object);
               break;
            case BODY:
               this.bodyRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY, object);
               break;
            case FILE:
               this.fileRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE, object);
               break;
            case PARAM:
               this.parameterRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM, object);
               break;
            case QUERY_PARAM:
               this.queryParameterRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM, object);
               break;
            case BODY_PARAM:
               this.bodyParameterRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM, object);
               break;
            case HEADER:
               this.headerRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER, object);
               break;
            case COOKIE:
               this.cookieRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE, object);
               break;
            case RESPONSE:
               this.responseRule = this.initComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.RESPONSE, object);
            case SCHEME:
         }
      }
   }

   public String getRequestURI() {
      return this.uri;
   }

   public Rule getURIRule() {
      return this.uriRule;
   }

   public String getMethod() {
      return this.method;
   }

   public Rule getDomainRule() {
      return this.domainRule;
   }

   public Rule getMethodRule() {
      return this.methodRule;
   }

   public Rule getHeaderRule() {
      return this.headerRule;
   }

   public Rule getCookieRule() {
      return this.cookieRule;
   }

   public Rule getParameterRule() {
      return this.parameterRule;
   }

   public Rule getBodyRule() {
      return this.bodyRule;
   }

   public Rule getFileRule() {
      return this.fileRule;
   }

   public boolean isPattern() {
      return this.pattern;
   }

   public Pattern getPathPattern() {
      return this.uriPattern;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.HTTP_REQUEST;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         switch (httpRequestComponent) {
            case URI:
               return this.uriRule;
            case METHOD:
               return this.methodRule;
            case REMOTE_IP:
               return this.remoteIPRule;
            case QUERY_STRING:
               return this.qsRule;
            case DOMAIN:
               return this.domainRule;
            case PORT:
               return this.portRule;
            case BODY:
               return this.bodyRule;
            case FILE:
               return this.fileRule;
            case PARAM:
               return this.parameterRule;
            case QUERY_PARAM:
               return this.queryParameterRule;
            case BODY_PARAM:
               return this.bodyParameterRule;
            case HEADER:
               return this.headerRule;
            case COOKIE:
               return this.cookieRule;
            case RESPONSE:
               return this.responseRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         switch (httpRequestComponent) {
            case URI:
               this.uriRule = subComponentRule;
               break;
            case METHOD:
               this.methodRule = subComponentRule;
               break;
            case REMOTE_IP:
               this.remoteIPRule = subComponentRule;
               break;
            case QUERY_STRING:
               this.qsRule = subComponentRule;
               break;
            case DOMAIN:
               this.domainRule = subComponentRule;
               break;
            case PORT:
               this.portRule = subComponentRule;
               break;
            case BODY:
               this.bodyRule = subComponentRule;
               break;
            case FILE:
               this.fileRule = subComponentRule;
               break;
            case PARAM:
               this.parameterRule = subComponentRule;
               break;
            case QUERY_PARAM:
               this.queryParameterRule = subComponentRule;
               break;
            case BODY_PARAM:
               this.bodyParameterRule = subComponentRule;
               break;
            case HEADER:
               this.headerRule = subComponentRule;
               break;
            case COOKIE:
               this.cookieRule = subComponentRule;
               break;
            case RESPONSE:
               this.responseRule = subComponentRule;
         }

         this.addComponentRule(httpRequestComponent, subComponentRule);
      }
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat ro = super.getData(format);
      if (this.pattern) {
         ro.put("PATTERN", true);
      }

      for (HttpRequestDefinition.HTTP_REQUEST_COMPONENT component : HttpRequestDefinition.HTTP_REQUEST_COMPONENT.values()) {
         switch (component) {
            case URI:
               if (this.uri != null) {
                  ro.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI.name(), this.uri);
               } else if (this.uriRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI.getName(), this.uriRule.getData(format));
               }
               break;
            case METHOD:
               if (this.method != null) {
                  ro.put("METHOD", this.method);
               } else if (this.methodRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD.getName(), this.methodRule.getData(format));
               }
               break;
            case REMOTE_IP:
               if (this.remoteIPRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP.getName(), this.remoteIPRule.getData(format));
               }
               break;
            case QUERY_STRING:
               if (this.qsRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_STRING.getName(), this.qsRule.getData(format));
               }
               break;
            case DOMAIN:
               if (this.domainRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN.getName(), this.domainRule.getData(format));
               }
               break;
            case PORT:
               if (this.portRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT.getName(), this.portRule.getData(format));
               }
               break;
            case BODY:
               if (this.bodyRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY.getName(), this.bodyRule.getData(format));
               }
               break;
            case FILE:
               if (this.fileRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE.getName(), this.fileRule.getData(format));
               }
               break;
            case PARAM:
               if (this.parameterRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM.getName(), this.parameterRule.getData(format));
               }
               break;
            case QUERY_PARAM:
               if (this.queryParameterRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM.getName(), this.queryParameterRule.getData(format));
               }
               break;
            case BODY_PARAM:
               if (this.bodyParameterRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM.getName(), this.bodyParameterRule.getData(format));
               }
               break;
            case HEADER:
               if (this.headerRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER.getName(), this.headerRule.getData(format));
               }
               break;
            case COOKIE:
               if (this.cookieRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE.getName(), this.cookieRule.getData(format));
               }
               break;
            case RESPONSE:
               if (this.responseRule != null) {
                  ro.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.RESPONSE.getName(), this.responseRule.getData(format));
               }
         }
      }

      return ro;
   }

   @Override
   public void create() {
      if (this.getReference() instanceof HttpRequestDefinition) {
         HttpRequestDefinition typedef = (HttpRequestDefinition)this.getReference();

         for (Property property : typedef.getProperties().values()) {
            if (property.isAllowedForLearn()) {
               Object propertyObject = typedef.getProperty(property);
               if (propertyObject != null) {
                  Rule propertyRule = this.getRuleEngineManager().getRuleWithLearning(this, propertyObject);
                  this.setPropertyRule(property, propertyRule);
               }
            }
         }

         for (Component component : typedef.getComponents().values()) {
            Object componentValue = typedef.getParsedComponentValue(component).getValue();
            if (componentValue != null) {
               if (component.isAllowedForLearn() && componentValue != null) {
                  Rule componentRule = this.getRuleEngineManager().getRuleWithLearning(this, componentValue);
                  this.setComponentRule(component, componentRule);
               }

               typedef.setValidatedComponentValue(component, componentValue);
            }
         }
      }
   }

   protected static class AbstractBuilder<R extends HttpRequestRule, B extends HttpRequestRule.AbstractBuilder<R, B>> extends ValueRule.AbstractBuilder<R, B> {
      protected AbstractBuilder(R rule) throws RuleException {
         super(rule);
      }

      public B domain(Rule domainRule) {
         this.getRule().domainRule = domainRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN, domainRule);
         return this.self();
      }

      public B path(Rule pathRule) {
         this.getRule().uriRule = pathRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI, pathRule);
         return this.self();
      }

      public B method(Rule methodRule) {
         this.getRule().methodRule = methodRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD, methodRule);
         return this.self();
      }

      public B remoteIP(Rule remoteIPRule) {
         this.getRule().remoteIPRule = remoteIPRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP, remoteIPRule);
         return this.self();
      }

      public B port(Rule portRule) {
         this.getRule().portRule = portRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT, portRule);
         return this.self();
      }

      public B body(Rule bodyRule) {
         this.getRule().bodyRule = bodyRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY, bodyRule);
         return this.self();
      }

      public B file(Rule fileRule) {
         this.getRule().fileRule = fileRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE, fileRule);
         return this.self();
      }

      public B param(Rule paramRule) {
         this.getRule().parameterRule = paramRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM, paramRule);
         return this.self();
      }

      public B queryParam(Rule paramRule) {
         this.getRule().queryParameterRule = paramRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM, paramRule);
         return this.self();
      }

      public B bodyParam(Rule paramRule) {
         this.getRule().bodyParameterRule = paramRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM, paramRule);
         return this.self();
      }

      public B header(Rule headerRule) {
         this.getRule().headerRule = headerRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER, headerRule);
         return this.self();
      }

      public B cookie(Rule cookieRule) {
         this.getRule().cookieRule = cookieRule;
         this.addComponentRule(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE, cookieRule);
         return this.self();
      }

      protected HttpRequestRule getRule() {
         return this.rule;
      }
   }

   public static final class Builder extends HttpRequestRule.AbstractBuilder<HttpRequestRule, HttpRequestRule.Builder> {
      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         super(new HttpRequestRule(ruleEngineManager));
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder cookie(Rule var1) {
         return super.cookie(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder header(Rule var1) {
         return super.header(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder bodyParam(Rule var1) {
         return super.bodyParam(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder queryParam(Rule var1) {
         return super.queryParam(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder param(Rule var1) {
         return super.param(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder file(Rule var1) {
         return super.file(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder body(Rule var1) {
         return super.body(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder port(Rule var1) {
         return super.port(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder remoteIP(Rule var1) {
         return super.remoteIP(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder method(Rule var1) {
         return super.method(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder path(Rule var1) {
         return super.path(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpRequestRule.AbstractBuilder domain(Rule var1) {
         return super.domain(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder action(Action var1) {
         return super.action(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2, StringDefinition.STRING_REFERENCE_FORMAT var3) throws RuleException {
         return super.operator(var1, var2, var3);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2) throws RuleException {
         return super.operator(var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1) throws RuleException {
         return super.operator(var1);
      }
   }
}
