package com.zoho.waf.plugin.spring;

import com.zoho.waf.util.XMLUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class SpringUtil {
   private static final Logger LOGGER = Logger.getLogger(SpringUtil.class.getName());

   private static SpringRequestHandlerMapping getRequestHandler() {
      return SpringContext.getBean(SpringRequestHandlerMapping.class);
   }

   public static String getAllAPIsInXML() {
      SpringRequestHandlerMapping handlerMapping = getRequestHandler();

      try {
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.newDocument();
         Element rootElement = doc.createElement("api");
         doc.appendChild(rootElement);
         Map<RequestMappingInfo, HandlerMethod> map = handlerMapping.getHandlerMethods().getHandlerMethods();

         for (RequestMappingInfo mapInfo : map.keySet()) {
            List<Element> params = new ArrayList<>();

            for (MethodParameter param : map.get(mapInfo).getMethodParameters()) {
               RequestParam requestParamAnnotation = (RequestParam)param.getParameterAnnotation(RequestParam.class);
               if (requestParamAnnotation != null) {
                  Element paramElement = doc.createElement("param");
                  paramElement.setAttribute("name", requestParamAnnotation.value());
                  params.add(paramElement);
               }
            }

            Set<String> urlsPatterns = mapInfo.getPatternsCondition().getPatterns();
            Set<RequestMethod> methods = mapInfo.getMethodsCondition().getMethods();

            for (String urlPattern : urlsPatterns) {
               for (RequestMethod method : methods) {
                  Element apiElement = doc.createElement("app-http-api");
                  apiElement.setAttribute("name", urlPattern);
                  apiElement.setAttribute("protocol", "http");
                  apiElement.setAttribute("path", urlPattern);
                  apiElement.setAttribute("method", method.toString());
                  if (params.size() > 0) {
                     for (Element paramElement : params) {
                        apiElement.appendChild(paramElement);
                     }
                  }

                  rootElement.appendChild(apiElement);
               }
            }
         }

         return XMLUtil.toString(doc);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Getting APIs of spring application failed.", (Throwable)var18);
         return null;
      }
   }
}
