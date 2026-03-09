package com.manageengine.ads.fw.common.export.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.export.ExportHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportAuditAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ExportAPI {
   private static final Logger LOGGER = Logger.getLogger(ExportAPI.class.getName());
   private static volatile ExportAPI instance = null;
   private static final boolean IS_EXPORT_AUDIT_REQUIRED;
   private static final boolean IGNORE_DEMO_CHECK = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.export.ignore_demo_check", "false"));

   private ExportAPI() {
   }

   public static ExportAPI getInstance() {
      if (instance == null) {
         synchronized (ExportAPI.class) {
            if (instance == null) {
               instance = new ExportAPI();
            }
         }
      }

      return instance;
   }

   private static boolean canContinueForDemo(ResponseBuilder responseBuilder) throws JSONException {
      if (!IGNORE_DEMO_CHECK && CommonUtil.isDemo()) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         responseBuilder.setCustomStatusMsg("ads.common.error.demo_mode");
         return false;
      } else {
         return true;
      }
   }

   public String exportData(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (canProcessRequest) {
            auditParams = this.preAuditExportOperation(requestHandler, "EXPORT_DATA");
            JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
            reqJSONObject.put("UNIQUE_ID", request.getSession().getId());
            JSONObject result = ExportHandler.getInstance().export(requestHandler.getUserID(), requestHandler.getLocale(), reqJSONObject);
            int status = result.optInt("STATUS");
            operationStatus = status == 1;
            responseBuilder.addKeyPair("STATUS", status);
            String statusMsg = result.optString("STATUS_MSG", null);
            if (statusMsg != null) {
               responseBuilder.setCustomStatusMsg(statusMsg);
            }
         }
      } catch (BaseStatusCode var12) {
         responseBuilder.setStatus(var12);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var12);
      } catch (Exception var13) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var13);
      }

      if (canProcessRequest) {
         this.postAuditExportOperation(requestHandler, "EXPORT_DATA", operationStatus, auditParams);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String exportHistory(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;

      try {
         auditParams = this.preAuditExportOperation(requestHandler, "EXPORT_HISTORY");
         JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
         JSONArray exportHistory;
         if (reqJSONObject.optString("operationType").equalsIgnoreCase("GET_PAGED_HISTORY")) {
            JSONObject exportHistoryObj = ExportHandler.getInstance()
               .history(
                  reqJSONObject.optLong("limit", 5L),
                  reqJSONObject.getLong("startFrom"),
                  reqJSONObject.optString("exportStatus", "ALL"),
                  requestHandler.getUserID()
               );
            exportHistory = exportHistoryObj.getJSONArray("EXPORT_HISTORY");
            responseBuilder.addKeyPair("totalCount", exportHistoryObj.getLong("totalCount"));
         } else {
            exportHistory = ExportHandler.getInstance().history(reqJSONObject.optLong("limit", 5L), requestHandler.getUserID());
         }

         responseBuilder.addKeyPair("EXPORT_HISTORY", exportHistory);
      } catch (BaseStatusCode var10) {
         responseBuilder.setStatus(var10);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      } catch (Exception var11) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var11);
      }

      this.postAuditExportOperation(requestHandler, "EXPORT_HISTORY", operationStatus, auditParams);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String removeExport(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (canProcessRequest) {
            auditParams = this.preAuditExportOperation(requestHandler, "REMOVE_EXPORT");
            JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
            JSONArray exportHistory = ExportHandler.getInstance().removeHistory(reqJSONObject, requestHandler.getUserID());
            responseBuilder.addKeyPair("EXPORT_HISTORY", exportHistory);
         }
      } catch (BaseStatusCode var10) {
         responseBuilder.setStatus(var10);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      } catch (Exception var11) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var11);
      }

      if (canProcessRequest) {
         this.postAuditExportOperation(requestHandler, "REMOVE_EXPORT", operationStatus, auditParams);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String removeAllExport(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (canProcessRequest) {
            auditParams = this.preAuditExportOperation(requestHandler, "REMOVE_ALL_EXPORT");
            boolean isAllDeleted = ExportHandler.getInstance().removeAll(requestHandler.getUserID());
            operationStatus = isAllDeleted;
            responseBuilder.addKeyPair("STATUS", isAllDeleted ? "SUCCESS" : "FAILED");
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var9);
      } catch (Exception var10) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      }

      if (canProcessRequest) {
         this.postAuditExportOperation(requestHandler, "REMOVE_ALL_EXPORT", operationStatus, auditParams);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String cancelExport(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (canProcessRequest) {
            auditParams = this.preAuditExportOperation(requestHandler, "CANCEL_EXPORT");
            JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
            ExportHandler.getInstance().cancelExport(reqJSONObject);
            responseBuilder.addKeyPair("STATUS", "SUCCESS");
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var9);
      } catch (Exception var10) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      }

      if (canProcessRequest) {
         this.postAuditExportOperation(requestHandler, "CANCEL_EXPORT", operationStatus, auditParams);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getExportSettings(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;

      try {
         auditParams = this.preAuditExportOperation(requestHandler, "GET_EXPORT_SETTINGS");
         JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
         JSONObject exportSetting = ExportHandler.getExportSetting(reqJSONObject.optLong("EXPORT_ENTITY_ID", -1L), requestHandler.getUserID());
         responseBuilder.addKeyPair("EXPORT_SETTING", exportSetting);
         responseBuilder.addKeyPair("STATUS", "SUCCESS");
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var9);
      } catch (Exception var10) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      }

      this.postAuditExportOperation(requestHandler, "GET_EXPORT_SETTINGS", operationStatus, auditParams);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveExportSettings(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = null;
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (canProcessRequest) {
            auditParams = this.preAuditExportOperation(requestHandler, "SAVE_EXPORT_SETTING");
            JSONObject reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
            ExportHandler.addUpdateExportSetting(reqJSONObject, requestHandler.getUserID());
            responseBuilder.addKeyPair("STATUS", "SUCCESS");
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var9);
      } catch (Exception var10) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         operationStatus = false;
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var10);
      }

      if (canProcessRequest) {
         this.postAuditExportOperation(requestHandler, "SAVE_EXPORT_SETTING", operationStatus, auditParams);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String downloadExport(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject auditParams = this.preAuditExportOperation(requestHandler, "DOWNLOAD_EXPORT");
      boolean operationStatus = true;
      boolean canProcessRequest = canContinueForDemo(responseBuilder);

      try {
         if (!canProcessRequest) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         JSONObject fileInfo = null;
         if (requestHandler.getRequestParameter("EXPORT_ID") != null) {
            Long exportId = Long.valueOf(requestHandler.getRequestParameter("EXPORT_ID"));

            try {
               fileInfo = ObjectFactory.getInstance().getExportAdapter().getFileInfo(exportId, false);
            } catch (Exception var18) {
               LOGGER.log(Level.SEVERE, "Exception occurred getting stream", (Throwable)var18);
               throw BaseStatusCode.getBaseStatusCode(5000);
            }
         } else {
            if (requestHandler.getRequestParameter("params") == null) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            JSONObject reqJSONObject = null;

            try {
               reqJSONObject = new JSONObject(requestHandler.getRequestParameter("params"));
               Long historyID = reqJSONObject.getLong("SCHEDULE_HISTORY_ID");
               if (historyID != null && historyID > 0L) {
                  fileInfo = ObjectFactory.getInstance().getExportAdapter().getFileInfo(historyID, true);
               }
            } catch (Exception var17) {
               LOGGER.log(Level.SEVERE, "Exception occurred getting stream", (Throwable)var17);
               throw BaseStatusCode.getBaseStatusCode(5000);
            }
         }

         Long exportUserId = fileInfo.optLong("USER_ID");
         String outputFileName = fileInfo.optString("FILE_NAME");
         if (ObjectFactory.getInstance().getExportAdapter().isExportDownloadAllowed(fileInfo) && outputFileName != null) {
            String contentType = requestHandler.getRequestParameter("CONTENT_TYPE");
            String exportMode = requestHandler.getRequestParameter("EXPORT_MODE");
            if (exportMode == null) {
               exportMode = "attachment";
            }

            try {
               int splitLength = outputFileName.split("[.]").length;
               String format = outputFileName.split("[.]")[splitLength - 1];
               contentType = contentType == null ? "application/" + format : "text/html";
               response.addHeader(
                  "Content-Disposition", exportMode + "; filename=" + URLEncoder.encode(ExportHandler.formReadableFileName(outputFileName), "UTF-8")
               );
               response.addHeader("DOWNLOADED_FILE_NAME", outputFileName);
               InputStream inputStream = ObjectFactory.getInstance().getFileAdapter().readUserFile(exportUserId, outputFileName);
               this.fillResponse(contentType, response, inputStream, outputFileName);
            } catch (Exception var16) {
               LOGGER.log(Level.SEVERE, "Exception occurred getting stream", (Throwable)var16);
               throw BaseStatusCode.getBaseStatusCode(5000);
            }
         }
      } catch (BaseStatusCode var19) {
         operationStatus = false;
         responseBuilder.setStatus(var19);
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var19);
      } catch (Exception var20) {
         operationStatus = false;
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var20);
      }

      this.postAuditExportOperation(requestHandler, "DOWNLOAD_EXPORT", operationStatus, auditParams);
      return null;
   }

   protected void fillResponse(String contentType, HttpServletResponse response, InputStream inputStream, String outputFileName) throws IOException {
      response.setContentType(contentType);

      try (
         BufferedInputStream bin = new BufferedInputStream(inputStream);
         BufferedOutputStream bout = new BufferedOutputStream(response.getOutputStream());
      ) {
         byte[] buff = new byte[32768];

         int len;
         while ((len = bin.read(buff)) > 0) {
            bout.write(buff, 0, len);
         }
      }
   }

   private JSONObject preAuditExportOperation(ClientRequestHandler requestObj, String operationName) {
      JSONObject auditParams = null;
      if (IS_EXPORT_AUDIT_REQUIRED) {
         try {
            ExportAuditAdapter auditAdapter = (ExportAuditAdapter)ObjectFactory.getInstance().getImpl("EXPORT_AUDIT_IMPL_CLASS");
            auditParams = auditAdapter.preAuditExportOperation(requestObj, operationName);
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var5);
         }
      }

      return auditParams;
   }

   private void postAuditExportOperation(ClientRequestHandler requestObj, String operationName, boolean operationStatus, JSONObject auditParams) {
      if (IS_EXPORT_AUDIT_REQUIRED) {
         try {
            ExportAuditAdapter auditAdapter = (ExportAuditAdapter)ObjectFactory.getInstance().getImpl("EXPORT_AUDIT_IMPL_CLASS");
            auditAdapter.postAuditExportOperation(requestObj, operationName, operationStatus, auditParams);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var6);
         }
      }
   }

   static {
      boolean isAuditRequired = false;

      try {
         ObjectFactory.getInstance();
         isAuditRequired = Boolean.valueOf(ObjectFactory.getServiceProperty("ads.export.is_audit_required", "false"));
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred while initialising audit required field :: ", (Throwable)var2);
      }

      IS_EXPORT_AUDIT_REQUIRED = isAuditRequired;
   }
}
