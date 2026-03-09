package com.zoho.waf.core.event.rule.util;

import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;

public final class WAFRuleEventUtil {
   public static EventConstant.EventField toEventField(Component component) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT reqComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         switch (reqComponent) {
            case URI:
               return EventConstant.EventField.REQUEST_URI;
            case METHOD:
               return EventConstant.EventField.METHOD;
            case PARAM:
               return EventConstant.EventField.PARAMS;
            case HEADER:
               return EventConstant.EventField.REQUEST_HEADERS;
            case REMOTE_IP:
               return EventConstant.EventField.REMOTE_IP;
         }
      } else if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT respComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         switch (respComponent) {
            case STATUS:
               return EventConstant.EventField.STATUS;
            case HEADER:
               return EventConstant.EventField.RESPONSE_HEADERS;
         }
      }

      return null;
   }
}
