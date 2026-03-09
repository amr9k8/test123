package com.zoho.waf.old.rule;

import java.util.Arrays;
import java.util.List;

public enum CONFIG {
   POLICY(
      Arrays.asList(
         COMPONENT.configurationmapping,
         COMPONENT.configurations,
         COMPONENT.policies,
         COMPONENT.http,
         COMPONENT.regexps,
         COMPONENT.jsonobject,
         COMPONENT.jsonarray,
         COMPONENT.html,
         COMPONENT.csv,
         COMPONENT.css,
         COMPONENT.attribute
      )
   ),
   HTTPPOLICY(
      Arrays.asList(
         COMPONENT.configurationmapping,
         COMPONENT.configurations,
         COMPONENT.policies,
         COMPONENT.http,
         COMPONENT.regexps,
         COMPONENT.jsonobject,
         COMPONENT.jsonarray,
         COMPONENT.html,
         COMPONENT.csv,
         COMPONENT.css,
         COMPONENT.attribute,
         COMPONENT.headers,
         COMPONENT.params,
         COMPONENT.requests
      )
   ),
   REQUEST(
      Arrays.asList(
         COMPONENT.remoteip,
         COMPONENT.param,
         COMPONENT.header,
         COMPONENT.file,
         COMPONENT.body,
         COMPONENT.response,
         COMPONENT.uri,
         COMPONENT.path,
         COMPONENT.method,
         COMPONENT.querystring,
         COMPONENT.server,
         COMPONENT.port
      )
   );

   List<COMPONENT> components;

   private CONFIG(List<COMPONENT> componentList) {
      this.components = componentList;
   }

   public COMPONENT getComponent(String componentName) {
      try {
         COMPONENT component = COMPONENT.valueOf(componentName);
         return this.components.contains(component) ? component : null;
      } catch (IllegalArgumentException var3) {
         return null;
      }
   }

   // $VF: synthetic method
   private static CONFIG[] $values() {
      return new CONFIG[]{POLICY, HTTPPOLICY, REQUEST};
   }
}
