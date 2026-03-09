package com.manageengine.adssp.server.api.idmf;

import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper.CONTEXT_HEADERS;
import java.util.HashMap;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class CAEndPointRequestWrapper extends ConditionalAccessRequestWrapper {
   private static Logger logger = Logger.getLogger(CAEndPointRequestWrapper.class.getName());

   public CAEndPointRequestWrapper(HttpServletRequest request) {
      super(request);
   }

   protected String getRemoteAddress(HttpServletRequest request) {
      return request.getHeader("X-CLIENT-REMOTE-ADDRESS");
   }

   protected HashMap<String, String> getContextHeaders(HttpServletRequest request) {
      HashMap<String, String> headersMap = new HashMap<>();

      for (CONTEXT_HEADERS header : CONTEXT_HEADERS.values()) {
         headersMap.put(header.toString(), request.getHeader("X-CLIENT-" + header.toString()));
      }

      return headersMap;
   }
}
