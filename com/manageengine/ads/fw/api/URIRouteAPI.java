package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.URLEncoder;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class URIRouteAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile URIRouteAPI instance = null;
   private static JSONObject resourceContentTypeMap = new JSONObject();

   protected URIRouteAPI() {
   }

   public static URIRouteAPI getInstance() {
      if (instance == null) {
         synchronized (URIRouteAPI.class) {
            if (instance == null) {
               instance = new URIRouteAPI();
            }
         }
      }

      return instance;
   }

   public String execute(HttpServletRequest request, HttpServletResponse response) {
      try {
         String requestURL = request.getParameter("url") != null ? request.getParameter("url") : request.getRequestURI();
         String locale = I18NUtil.getLocale(request).toString();
         Long productId = Long.parseLong(request.getParameter("productId"));
         boolean isResource = Boolean.parseBoolean(request.getParameter("isResource"));
         if (!isResource && request.getUserPrincipal() == null) {
            response.setContentType("text/html");
            response.getWriter().write("session expired");
            return null;
         }

         String reportType = request.getParameter("reportType");
         String fileFormat = request.getParameter("FILE_FORMAT");
         boolean isAction = Boolean.valueOf(request.getParameter("isAction"));
         if (fileFormat != null) {
            reportType = fileFormat;
         }

         Enumeration<String> reqParams = request.getParameterNames();
         Properties params = new Properties();
         Integer readTimeout = null;

         while (reqParams.hasMoreElements()) {
            String key = reqParams.nextElement();
            if (!key.equalsIgnoreCase("url") && !key.equalsIgnoreCase("isResource") && !key.equalsIgnoreCase("isAction")) {
               if (key.toLowerCase().contains("csrf")) {
                  params.put(key, request.getParameter(key));
               } else {
                  params.put(key, Base64.encodeBase64URLSafeString(StrUtil.decodeURIComponent(request.getParameter(key)).getBytes("UTF-8")));
               }
            } else if (key.equalsIgnoreCase("url")) {
               String replaceURL = request.getParameter(key).replace("/fw/forward", "");
               params.put(key, URLEncoder.encode(replaceURL.startsWith("/") ? replaceURL : "/" + replaceURL, "UTF-8"));
            } else {
               params.put(key, URLEncoder.encode(request.getParameter(key), "UTF-8"));
            }

            if (key.equals("SET_READ_TIMEOUT")) {
               try {
                  readTimeout = Integer.parseInt(request.getParameter(key));
               } catch (Exception var22) {
                  out.log(Level.INFO, "Exception while parsing readTimeout");
               }
            }
         }

         params.put("locale", locale);
         params.put("includeHeaders", "true");
         RestAPI restAPI = new RestAPI(readTimeout);
         this.customiseReqParams(params, request);
         byte[] responseData = restAPI.getConnectionData(productId, "GET_URI_RESPONSE", params);
         JSONObject responseHeaders = restAPI.getResponseHeaders();
         if (responseHeaders.has("content-disposition")) {
            response.setHeader("content-type", responseHeaders.optString("content-type", null));
            String contentDisposition = responseHeaders.optString("content-disposition", null);
            if (contentDisposition.contains("inline;")) {
               contentDisposition = contentDisposition.replaceFirst("inline", "attachment");
            }

            response.setHeader("content-disposition", contentDisposition);
            response.getOutputStream().write(responseData);
            return null;
         }

         if (isAction) {
            try {
               if (responseHeaders.has("content-type") && responseHeaders.optString("content-type").contains("json")) {
                  String responseString = new String(responseData, "UTF-8");
                  if (responseString.startsWith("{")) {
                     JSONObject resp = new JSONObject(responseString);
                     if (resp.has("hashChange")) {
                        response.setStatus(307);
                        response.setHeader("Location", resp.optString("redirectLocation", null));
                        response.getOutputStream().write("redirecting...".getBytes());
                     } else if (resp.has("error")) {
                        out.log(Level.INFO, " Request failed for URL : " + requestURL + "with error : " + resp.optString("error", null));
                     } else {
                        response.getWriter().println(responseString);
                     }
                  } else {
                     response.getWriter().println(responseString);
                  }
               } else {
                  CommonUtil.setResponseText(response, new String(responseData, "UTF-8"));
               }

               return null;
            } catch (Exception var23) {
               out.log(Level.INFO, "Exception while parsing response for url : " + requestURL);
               throw var23;
            }
         }

         Iterator iterator = resourceContentTypeMap.keys();

         while (iterator.hasNext()) {
            String resourceType = (String)iterator.next();
            if (requestURL.contains(resourceType)) {
               response.setContentType(resourceContentTypeMap.optString(resourceType, null));
               response.setHeader("Cache-Control", "max-age=86400");
               break;
            }
         }

         if (reportType != null) {
            response.getOutputStream().write(responseData);
            return null;
         }

         if (isResource) {
            if (requestURL.contains(".js")) {
               String responseString = new String(Base64.decodeBase64(responseData));
               String forwardURLPattern = CommonUtil.getProductParamValue("FORWARD_URL_PATTERN");
               if (forwardURLPattern != null) {
                  String[] forwardURLsPattern = forwardURLPattern.split(",");

                  for (int i = 0; i < forwardURLsPattern.length; i++) {
                     String appendString = forwardURLsPattern[i].split("\\|")[0];
                     responseString = responseString.replaceAll(forwardURLsPattern[i], "/fw/forward" + appendString.replace("\\", ""));
                  }
               }

               response.getOutputStream().write(responseString.getBytes("UTF-8"));
            } else {
               response.getOutputStream().write(Base64.decodeBase64(responseData));
            }
         } else {
            response.setContentType(responseHeaders.optString("content-type", "text/plain"));
            response.getWriter().println(new String(responseData, "UTF-8"));
         }
      } catch (Exception var24) {
         String errorMessage = var24.getMessage();
         if (errorMessage != null && errorMessage.contains("Server returned HTTP response code: 401")) {
            try {
               response.sendError(401);
            } catch (Exception var21) {
               out.log(Level.INFO, "Exception in URIRouteAction:sendError()::" + var24.getMessage());
            }
         }

         out.log(Level.INFO, "Exception in URIRouteAction:execute()::" + var24.getMessage());
      }

      return null;
   }

   protected void customiseReqParams(Properties param, HttpServletRequest request) {
   }

   static {
      try {
         resourceContentTypeMap.put("png", "image/png;charset=UTF-8");
         resourceContentTypeMap.put("gif", "image/gif;charset=UTF-8");
         resourceContentTypeMap.put("jpg", "image/jpg;charset=UTF-8");
         resourceContentTypeMap.put("css", "text/css");
         resourceContentTypeMap.put(".js", "text/javascript;charset=UTF-8");
         resourceContentTypeMap.put("woff", "font/woff;charset=UTF-8");
         resourceContentTypeMap.put("ttf", "font/ttf;charset=UTF-8");
         resourceContentTypeMap.put("eot", "font/eot;charset=UTF-8");
      } catch (Exception var1) {
         out.log(Level.INFO, "", (Throwable)var1);
      }
   }
}
