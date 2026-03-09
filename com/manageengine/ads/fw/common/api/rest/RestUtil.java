package com.manageengine.ads.fw.common.api.rest;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.ads.fw.common.api.RestAPIAdapter;
import com.manageengine.ads.fw.common.api.rest.model.FormData;
import com.manageengine.ads.fw.common.api.rest.response.APIResponse;
import com.manageengine.ads.fw.common.exception.ADSError;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RestUtil {
   private static Logger logger = Logger.getLogger(RestUtil.class.getName());

   public static void setHttpResponse(HttpServletResponse response, APIResponse apiResponse) {
      try {
         response.setStatus(apiResponse.getStatus());
         setResponseHeaders(response, apiResponse);
         writeContent(response, apiResponse);
      } catch (IOException var3) {
         logger.log(Level.SEVERE, "Error occured while setting APIResponse ", (Throwable)var3);
         throw new RuntimeException(var3);
      }
   }

   private static void setResponseHeaders(HttpServletResponse response, APIResponse apiResponse) {
      response.setContentType(apiResponse.getContentType());
      response.setCharacterEncoding(apiResponse.getCharacterEncoding());
      Map<String, String> headers = apiResponse.getHeaders();
      if (!headers.isEmpty()) {
         for (Entry<String, String> entry : headers.entrySet()) {
            response.setHeader(entry.getKey(), entry.getValue());
         }
      }
   }

   private static void writeContent(HttpServletResponse response, APIResponse apiResponse) throws IOException {
      if (apiResponse.isStreamContent()) {
         try (InputStream responseFileStream = apiResponse.getStreamContent()) {
            OutputStream outputStream = response.getOutputStream();
            byte[] buffer = new byte[4096];

            int bytesRead;
            while ((bytesRead = responseFileStream.read(buffer)) != -1) {
               outputStream.write(buffer, 0, bytesRead);
            }

            outputStream.flush();
         } catch (IOException var17) {
            throw new RuntimeException("Error occurred while reading the input stream in APIResponse", var17);
         }
      } else {
         response.getWriter().write(apiResponse.getContent());
      }
   }

   public static HashMap<String, String> getPathResourceLocators(HttpServletRequest request) {
      HashMap<String, String> resourceMap = (HashMap<String, String>)request.getAttribute("adsPathResourceMap");
      if (resourceMap != null) {
         return resourceMap;
      } else {
         try {
            resourceMap = new HashMap<>();
            RestAPIAdapter restAPIAdapter = ObjectFactory.getInstance().getRestAPIAdapterImpl();
            String[] uri = request.getRequestURI().split("/");

            for (int index = 1; index < uri.length - 1; index++) {
               String resource = uri[index];
               if (restAPIAdapter.isValidPathResource(resource)) {
                  resourceMap.put(resource, uri[index + 1]);
               }
            }

            request.setAttribute("adsPathResourceMap", resourceMap);
         } catch (Exception var6) {
            var6.printStackTrace();
         }

         return resourceMap;
      }
   }

   public static String getRequestBodyAsString(HttpServletRequest request) {
      StringBuilder sb = new StringBuilder();

      String line;
      try (BufferedReader reader = request.getReader()) {
         while ((line = reader.readLine()) != null) {
            sb.append(line);
         }
      } catch (IOException var15) {
         logger.log(Level.SEVERE, "Error occured while getting body from request ", (Throwable)var15);
         throw new ADSException(ADSInternalError.I_O_EXCEPTION, var15);
      }

      return sb.toString();
   }

   public static Object getRequestBodyAsJSON(HttpServletRequest request) {
      String jsonBody = getRequestBodyAsString(request);

      try {
         if (jsonBody.startsWith("{")) {
            return new JSONObject(jsonBody);
         } else if (jsonBody.startsWith("[")) {
            return new JSONArray(jsonBody);
         } else {
            throw new ADSException(ADSError.BAD_REQUEST, "Unsupported JSON type");
         }
      } catch (JSONException var3) {
         throw new ADSException(ADSError.BAD_REQUEST, "Unsupported JSON type");
      }
   }

   public static FormData getFormData(HttpServletRequest request) {
      SecurityRequestWrapper securityRequestWrapper = (SecurityRequestWrapper)request;
      List<UploadedFileItem> fileItems = securityRequestWrapper.getMultipartFiles();
      Map<String, String[]> parameterMap = request.getParameterMap();
      return new FormData(fileItems, parameterMap);
   }
}
