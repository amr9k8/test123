package com.manageengine.ads.fw.common.util;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.json.JSONException;
import org.json.JSONObject;

public class ServletRequestHandler {
   private static final Logger LOGGER = Logger.getLogger(ServletRequestHandler.class.getName());

   public static boolean isMultipartRequest(HttpServletRequest request) {
      boolean isMultipart = false;
      if (request.getContentType() != null && request.getContentType().toLowerCase().contains("multipart/form-data")) {
         isMultipart = true;
      }

      return isMultipart;
   }

   public static List<FileItem> getMultipartItemList(HttpServletRequest request) {
      List<FileItem> requestItemList = new ArrayList<>();

      try {
         DiskFileItemFactory factory = new DiskFileItemFactory(0, null);
         ServletFileUpload upload = new ServletFileUpload(factory);
         requestItemList = upload.parseRequest(request);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while fetching all multipart items in request: ", (Throwable)var4);
      }

      return requestItemList;
   }

   public static JSONObject getMultipartRequestParamters(List<FileItem> items) {
      JSONObject requestParams = new JSONObject();

      try {
         for (int i = 0; i < items.size(); i++) {
            FileItem item = items.get(i);
            if (item.isFormField()) {
               String fieldName = item.getFieldName();
               String fieldValue = item.getString();
               requestParams.put(fieldName, fieldValue);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while fetching all multipart params in request: ", (Throwable)var6);
      }

      return requestParams;
   }

   public static JSONObject getMultipartRequestParamters(HttpServletRequest request) throws JSONException {
      List requestItem = null;
      JSONObject requestParams = null;
      JSONObject requestParameters = new JSONObject();
      if (!isInstanceOfSecurityWrapper(request) && isMultipartRequest(request)) {
         requestItem = getMultipartItemList(request);
         requestParams = getMultipartRequestParamters(requestItem);
         requestParameters.putOpt("REQUEST_ITEMS", requestItem);
         requestParameters.put("REQUEST_PARAMS", requestParams);
      } else {
         requestParams = getRequestParameters(request);
         requestParameters.put("REQUEST_PARAMS", requestParams);
      }

      return requestParameters;
   }

   public static JSONObject getRequestParameters(HttpServletRequest request) {
      JSONObject requestParams = new JSONObject();

      try {
         Map<String, String[]> parameters = request.getParameterMap();
         boolean isParamsEncoded = request.getParameterMap().containsKey("IS_PARAM_ENCODED");

         for (String parameter : parameters.keySet()) {
            String value = isParamsEncoded ? URLDecoder.decode(parameters.get(parameter)[0], "UTF-8") : parameters.get(parameter)[0];
            requestParams.put(parameter, value);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while fetching all params in request: ", (Throwable)var7);
      }

      return requestParams;
   }

   public static boolean isInstanceOfSecurityWrapper(HttpServletRequest request) {
      try {
         return request.getClass().isAssignableFrom(Class.forName("com.adventnet.iam.security.SecurityRequestWrapper"));
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Error in checking instanceOf security wrapper {0}", var2.getMessage());
         return false;
      }
   }
}
