package com.manageengine.ads.fw.onpremise.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.ZipParameters;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONObject;

public class DocumentBasedRuleAnalyzer {
   private static final Logger LOGGER = Logger.getLogger(DocumentBasedRuleAnalyzer.class.getName());
   private static final String SERVER_HOME = System.getProperty("server.home");
   private static final String TYPE = "DOCUMENT_FILE";
   private static final String PASSWORD = getPassword();
   private static final String SAMPLE_FILE_NAME_EXTENSION = "docx";
   private static final String COMPLIANCE_FOLDER_PATH = SERVER_HOME + File.separator + "Compliance";
   private static final String DOCUMENTS_FOLDER_PATH = COMPLIANCE_FOLDER_PATH + File.separator + "UploadedDocuments";
   private static final String SAMPLE_DOCUMENT_FOLDER_PATH = COMPLIANCE_FOLDER_PATH + File.separator + "SampleDocuments";
   private static volatile DocumentBasedRuleAnalyzer instance = null;

   public static DocumentBasedRuleAnalyzer getInstance() {
      if (instance == null) {
         synchronized (DocumentBasedRuleAnalyzer.class) {
            if (instance == null) {
               instance = new DocumentBasedRuleAnalyzer();
            }
         }
      }

      return instance;
   }

   private static String getUniquePassword() {
      return UUID.randomUUID().toString();
   }

   public static String getPlainText(String cipherText) {
      return CryptoUtil.decrypt(cipherText);
   }

   public static String getPassword() {
      String cipherText = PersistenceInitializer.getConfigurationValue("ComplianceDocumentPassword");
      if (cipherText != null && !cipherText.isEmpty()) {
         String plainText = getPlainText(cipherText);
         if (plainText.equals(cipherText)) {
            setPassword(plainText);
         }

         return plainText;
      } else {
         String plainText = getUniquePassword();
         setPassword(plainText);
         return plainText;
      }
   }

   public static void setPassword(String plainText) {
      try {
         String cipherText = CryptoUtil.encrypt(plainText);
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("ComplianceDocumentPassword", cipherText);
         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
         PersistenceInitializer.loadPersistenceConfigurations();
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }

   public void copyDecryptedDocumentToFolder(Long fileId, String fileName, String folderPath) {
      try {
         Files.copy(this.getDocumentInputStream(fileId), SecurityFileUtil.getPath(folderPath + File.separator + fileName, SERVER_HOME));
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "IOException Occured while Copying Document", (Throwable)var5);
      } catch (DataAccessException var6) {
         LOGGER.log(Level.SEVERE, "DataAccess Exception Occured while Copying Document", (Throwable)var6);
      } catch (BaseStatusCode var7) {
         LOGGER.log(Level.SEVERE, "Exception Occured while copying document", (Throwable)var7);
      }
   }

   public static void createZipFile(File file, String password, ZipParameters zipParams, File uploadFile) {
      try (FileOutputStream fileOutputStream = new FileOutputStream(file.getAbsolutePath())) {
         ZipOutputStream zipOutputStream = new ZipOutputStream(fileOutputStream, password.toCharArray());
         Throwable var7 = null;

         try {
            zipOutputStream.putNextEntry(zipParams);
            zipOutputStream.write(Files.readAllBytes(SecurityFileUtil.getPath(uploadFile.getPath(), SERVER_HOME)));
         } catch (Throwable var32) {
            var7 = var32;
            throw var32;
         } finally {
            if (zipOutputStream != null) {
               if (var7 != null) {
                  try {
                     zipOutputStream.close();
                  } catch (Throwable var31) {
                     var7.addSuppressed(var31);
                  }
               } else {
                  zipOutputStream.close();
               }
            }
         }
      } catch (Exception var36) {
         throw new RuntimeException(var36);
      }
   }

   public void uploadDocument(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         Long actId = Long.parseLong(requestHandler.getRequestParameter("ACT_ID"));
         SelectQuery selectQuery = this.getDocumentsQuery();
         selectQuery.setCriteria(new Criteria(new Column("CompliancePolicyAct", "ACT_ID"), actId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject.containsTable("FwComplianceDocuments")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } else {
            Row layoutRow = dataObject.getFirstRow("ADSLayout");
            String policyName = (String)layoutRow.get("LAYOUT_NAME");
            String serverZipName = policyName + "_" + actId + ".zip";
            File zipPathFile = SecurityFileUtil.getFile(DOCUMENTS_FOLDER_PATH + File.separator + serverZipName, DOCUMENTS_FOLDER_PATH);
            if (!zipPathFile.getParentFile().exists()) {
               Files.createDirectories(zipPathFile.getParentFile().toPath());
            }

            JSONObject uploadedFileData = FileUtil.getFileFromRequest(request, "DOCUMENT_FILE");
            if (!uploadedFileData.isEmpty()) {
               File uploadedFile = (File)uploadedFileData.get("FILE");
               String uploadedFileName = uploadedFileData.optString("FILE_NAME", null);
               ZipParameters zipParams = ExportManager.getZipParams(uploadedFileName, "");
               if (!zipPathFile.exists()) {
                  FileUtil.deleteFile(zipPathFile);
               }

               createZipFile(zipPathFile, PASSWORD, zipParams, uploadedFile);
               Row newDocumentRow = new Row("FwComplianceDocuments");
               newDocumentRow.set("FILE_NAME", serverZipName);
               newDocumentRow.set("UPLOADED_FILE_NAME", uploadedFileName);
               newDocumentRow.set("ACT_ID", actId);
               DataObject dobj = new WritableDataObject();
               dobj.addRow(newDocumentRow);
               CommonUtil.getPersistence().add(dobj);
               Long fileId = (Long)Objects.requireNonNull(
                     DBUtil.getFirstRow("FwComplianceDocuments", new Criteria(Column.getColumn("FwComplianceDocuments", "ACT_ID"), actId, 0))
                  )
                  .get("DOCUMENT_ID");
               CommonUtil.getPersistence().update(dataObject);
               responseBuilder.addKeyPair("FILE_ID", fileId);
               responseBuilder.addKeyPair("FILE_NAME", uploadedFileName);
               Row complianceRow = dataObject.getRow("CompliancePolicy");
               long complianceId = (Long)complianceRow.get("POLICY_ID");
               ComplianceHandler.percentageAnalysis(complianceId, !(Boolean)complianceRow.get("IS_PREDEFINED"), true);
            }
         }
      } catch (BaseStatusCode var22) {
         responseBuilder.setStatus(var22);
         LOGGER.log(Level.SEVERE, "Exception while uploading document", (Throwable)var22);
      } catch (Exception var23) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         LOGGER.log(Level.SEVERE, "Exception while uploading document", (Throwable)var23);
      }

      CommonUtil.setResponseText(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   private SelectQuery getDocumentsQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      selectQuery.addJoin(new Join("CompliancePolicy", "CompliancePolicyAct", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
      selectQuery.addJoin(new Join("CompliancePolicyAct", "FwComplianceDocuments", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return selectQuery;
   }

   public void removeDocument(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         long fileID = Long.parseLong(requestHandler.getRequestParameter("FILE_ID"));
         SelectQuery selectQuery = this.getDocumentsQuery();
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwComplianceDocuments", "DOCUMENT_ID"), fileID, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject.containsTable("FwComplianceDocuments")) {
            Row documentRow = dataObject.getFirstRow("FwComplianceDocuments");
            String zipFileName = (String)documentRow.get("FILE_NAME");
            File serverFile = new File(DOCUMENTS_FOLDER_PATH + File.separator + zipFileName);
            if (serverFile.exists() && !serverFile.isDirectory()) {
               FileUtil.deleteFile(serverFile);
            }

            CommonUtil.getPersistence().delete(documentRow);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }

         Row complianceRow = dataObject.getRow("CompliancePolicy");
         long complianceId = (Long)complianceRow.get("POLICY_ID");
         ComplianceHandler.percentageAnalysis(complianceId, !(Boolean)complianceRow.get("IS_PREDEFINED"), true);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception Occured while Removing Document", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
      }

      CommonUtil.setResponseText(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public InputStream getDocumentInputStream(String zipFileName, String uploadedFileName) throws IOException, BaseStatusCode {
      File file = new File(DOCUMENTS_FOLDER_PATH + File.separator + zipFileName);
      ZipFile zipFile = new ZipFile(file);
      Throwable var6 = null;

      final String zipExtractLocation;
      try {
         if (zipFile.isEncrypted()) {
            zipFile.setPassword(getPassword().toCharArray());
         }

         zipExtractLocation = DOCUMENTS_FOLDER_PATH + File.separator + FilenameUtils.removeExtension(zipFileName);
         zipFile.extractAll(zipExtractLocation);
      } catch (Throwable var15) {
         var6 = var15;
         throw var15;
      } finally {
         if (zipFile != null) {
            if (var6 != null) {
               try {
                  zipFile.close();
               } catch (Throwable var14) {
                  var6.addSuppressed(var14);
               }
            } else {
               zipFile.close();
            }
         }
      }

      return new FileInputStream(SecurityFileUtil.getFile(zipExtractLocation + File.separator + uploadedFileName, DOCUMENTS_FOLDER_PATH)) {
         @Override
         public void close() throws IOException {
            super.close();
            FileUtil.deleteDir(new File(zipExtractLocation));
         }
      };
   }

   public InputStream getDocumentInputStream(Long fileId) throws BaseStatusCode, DataAccessException, IOException {
      SelectQuery selectQuery = this.getDocumentsQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwComplianceDocuments", "DOCUMENT_ID"), fileId, 0));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      if (dataObject.containsTable("FwComplianceDocuments")) {
         Row documentRow = dataObject.getFirstRow("FwComplianceDocuments");
         String zipFileName = (String)documentRow.get("FILE_NAME");
         String uploadedFileName = (String)documentRow.get("UPLOADED_FILE_NAME");
         return this.getDocumentInputStream(zipFileName, uploadedFileName);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public void downloadDocument(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(requestHandler.getLocale());
         if (requestHandler.getRequestParameter("DOCUMENT_TYPE").equals("UPLOADED")) {
            Long fileId = Long.parseLong(requestHandler.getRequestParameter("FILE_ID"));
            SelectQuery selectQuery = this.getDocumentsQuery();
            selectQuery.setCriteria(new Criteria(Column.getColumn("FwComplianceDocuments", "DOCUMENT_ID"), fileId, 0));
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            if (dataObject.containsTable("FwComplianceDocuments")) {
               Row documentRow = dataObject.getFirstRow("FwComplianceDocuments");
               String zipFileName = (String)documentRow.get("FILE_NAME");
               String uploadedFileName = (String)documentRow.get("UPLOADED_FILE_NAME");
               String format = FilenameUtils.getExtension(uploadedFileName);
               this.fillResponse("application/" + format, uploadedFileName, response, this.getDocumentInputStream(zipFileName, uploadedFileName));
               return;
            }

            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } else if (requestHandler.getRequestParameter("DOCUMENT_TYPE").equals("SAMPLE")) {
            long actID = Long.parseLong(requestHandler.getRequestParameter("ACT_ID"));
            SelectQuery documentQuery = this.getDocumentsQuery();
            documentQuery.setCriteria(new Criteria(Column.getColumn("CompliancePolicyAct", "ACT_ID"), actID, 0));
            Row actRow = CommonUtil.getPersistence().get(documentQuery).getFirstRow("CompliancePolicyAct");
            if (actRow != null) {
               String complianceName = (String)actRow.get("ACT_NAME");
               String contentType = "application/docx";
               this.fillResponse(
                  contentType,
                  rb.getString(complianceName) + "." + "docx",
                  response,
                  Files.newInputStream(Paths.get(SAMPLE_DOCUMENT_FOLDER_PATH + File.separator + complianceName + "." + "docx"))
               );
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
            }

            return;
         }
      } catch (IOException var13) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
      }

      CommonUtil.setResponseText(response, responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void fillResponse(String contentType, String downloadFileName, HttpServletResponse response, InputStream inputStream) throws IOException {
      response.setContentType(contentType);
      response.addHeader("Content-Disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode(downloadFileName, "UTF-8").replace("+", "%20"));
      response.addHeader("DOWNLOADED_FILE_NAME", downloadFileName);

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

      inputStream.close();
   }
}
