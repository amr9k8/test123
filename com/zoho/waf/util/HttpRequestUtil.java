package com.zoho.waf.util;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.output.DeferredFileOutputStream;

public class HttpRequestUtil {
   private static final Logger LOGGER = Logger.getLogger(HttpRequestUtil.class.getName());

   public static Object getValidatedComponentValue(Component component, HttpRequestDefinition request) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         switch (httpComponent) {
            case URI:
               return request.getURI();
            case METHOD:
               return request.getMethod();
            case REMOTE_IP:
               return request.getRemoteAddr();
            case QUERY_STRING:
               return request.getQueryString();
            case QUERY_PARAM:
               return request.getQueryParameterMap();
            case DOMAIN:
               return request.getServerName();
            case PORT:
               return request.getServerPort();
            case BODY_PARAM:
               return request.getBodyParameterMap();
            case BODY:
               try {
                  return request.getRequestBody();
               } catch (IOException var4) {
                  LOGGER.log(Level.SEVERE, "{0}", var4.getMessage());
               }
            case PARAM:
               return request.getParameterMap();
            case HEADER:
               return request.getHeaderMap();
            case RESPONSE:
               return request.getResponse();
         }
      }

      return null;
   }

   public static String getPath(String servletPath, String pathInfo) {
      String uri = servletPath != null ? servletPath : "";
      if (pathInfo != null) {
         uri = uri + pathInfo;
      }

      return uri;
   }

   public static Map<String, String[]> getQueryParameterMap(String characterEncoding, String queryString) {
      Map<String, String[]> queryParameterMap = new HashMap<>();
      if (characterEncoding != null && queryString != null) {
         String[] params = queryString.split("&");

         for (String param : params) {
            if (WAFCommonUtil.isValid(param)) {
               String[] paramNameValuePair = param.split("=", 2);
               String queryParamName = decode(paramNameValuePair[0], characterEncoding);
               String queryParamValue = "";
               if (paramNameValuePair.length > 1) {
                  queryParamValue = decode(paramNameValuePair[1], characterEncoding);
               }

               if (queryParamName != null && queryParamValue != null) {
                  MapUtil.addToMap(queryParameterMap, queryParamName, queryParamValue);
               }
            }
         }
      }

      return queryParameterMap;
   }

   private static String decode(String input, String characterEncoding) {
      try {
         return input == null ? "null" : URLDecoder.decode(input, characterEncoding);
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "Error in character decoding : {0}", var3.getMessage());
         return null;
      }
   }

   public static Map<String, String[]> extractBodyParameters(Map<String, String[]> queryParameterMap, Map<String, String[]> fullParameterMap) {
      Map<String, String[]> bodyParameterMap = new HashMap<>();
      if (fullParameterMap != null && !fullParameterMap.isEmpty()) {
         for (Entry<String, String[]> parameterEntry : fullParameterMap.entrySet()) {
            String paramName = parameterEntry.getKey();
            String[] paramValue = parameterEntry.getValue();
            if (queryParameterMap != null) {
               String[] queryParamValue = queryParameterMap.get(paramName);
               if (queryParamValue != null) {
                  List<String> paramValueAsList = new ArrayList<>(Arrays.asList(paramValue));
                  paramValueAsList.removeAll(Arrays.asList(queryParamValue));
                  if (paramValueAsList.isEmpty()) {
                     continue;
                  }

                  paramValue = paramValueAsList.toArray(new String[paramValueAsList.size()]);
               }
            }

            bodyParameterMap.put(paramName, paramValue);
         }
      }

      return bodyParameterMap;
   }

   public static Map<String, String[]> removeEmptyParameterValues(Map<String, String[]> superParameterMap) {
      Map<String, String[]> parameterMap = new HashMap<>(superParameterMap.size());

      for (Entry<String, String[]> paramEntry : superParameterMap.entrySet()) {
         if (!WAFCommonUtil.isEmpty(paramEntry.getValue())) {
            parameterMap.put(paramEntry.getKey(), paramEntry.getValue());
         }
      }

      return parameterMap;
   }

   public static void cleanUpTempFiles(Map<String, List<UploadedFileItem>> uploadedFiles, DeferredFileOutputStream dfos) {
      if (uploadedFiles != null) {
         for (List<UploadedFileItem> files : uploadedFiles.values()) {
            for (UploadedFileItem fileItem : files) {
               fileItem.getTmpFile().delete();
            }
         }

         Map<String, List<UploadedFileItem>> var6 = null;
      }

      if (dfos != null && !dfos.isInMemory()) {
         File outputFile = dfos.getFile();
         if (outputFile != null && outputFile.exists()) {
            outputFile.delete();
         }
      }
   }

   public static ParsedObject getParsedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent, HttpAPIDefinition request) {
      Object value = null;

      try {
         switch (httpComponent) {
            case URI:
               value = request.getURI();
               break;
            case METHOD:
               value = request.getMethod();
               break;
            case REMOTE_IP:
               value = request.getRemoteAddr();
               break;
            case QUERY_STRING:
               value = request.getParsedQueryString();
               break;
            case QUERY_PARAM:
               value = request.getParsedQueryParameterMap();
               break;
            case DOMAIN:
               value = request.getServerName();
               break;
            case PORT:
               value = request.getServerPort();
               break;
            case BODY_PARAM:
               value = request.getParsedBodyParameterMap();
            case BODY:
            case RESPONSE:
            default:
               break;
            case PARAM:
               value = request.getParsedParameterMap();
               break;
            case HEADER:
               value = request.getParsedHeaderMap();
               break;
            case FILE:
               value = request.getParsedUploadedFiles();
               break;
            case COOKIE:
               value = request.getParsedCookies();
         }
      } catch (Exception var4) {
         throw new RuntimeException(ParseErrorCode.REQUEST_PARSING_FAILED.getMessage(), var4);
      }

      return new ParsedObject(value);
   }

   public static String constructQueryString(Map<String, String[]> paramMap, String characterEncoding) {
      if (paramMap != null && !paramMap.isEmpty()) {
         StringBuilder params = new StringBuilder();
         Iterator<String> paramNames = paramMap.keySet().iterator();

         while (paramNames.hasNext()) {
            String name = encode(paramNames.next(), characterEncoding);

            for (String value : paramMap.get(name)) {
               if (characterEncoding != null) {
                  value = encode(value, characterEncoding);
               }

               params.append(name).append("=").append(value).append("&");
            }
         }

         params.setLength(params.length() - 1);
         return params.toString();
      } else {
         return null;
      }
   }

   private static String encode(String input, String characterEncoding) {
      try {
         return HttpUtil.encode(input, characterEncoding);
      } catch (UnsupportedEncodingException var3) {
         LOGGER.log(Level.SEVERE, "The UnsupportedEncoding Exception : {0} occurred while encoding queryString", var3.getMessage());
         return null;
      }
   }
}
