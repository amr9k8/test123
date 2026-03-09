package com.manageengine.ads.fw.common.credentials.tfa;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSCredentialTFAHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSCredentialTFAHandler.class.getName());
   private static final String[] SECURE_KEYS = new String[]{"USERNAME", "PASSWORD"};

   public static Long createTFABuffer(JSONObject credentialProps) {
      try {
         DataObject tfaBufferDO = new WritableDataObject();
         Row tfaBufferRow = new Row("ADSCredentialTFABuffer");
         tfaBufferRow.set("TFA_PROPS", credentialProps.toString());
         tfaBufferRow.set("TFA_REQUEST_STATUS", 0);
         tfaBufferDO.addRow(tfaBufferRow);
         tfaBufferDO = DBHandler.getPersistenceObject().add(tfaBufferDO);
         return (Long)tfaBufferDO.getRow("ADSCredentialTFABuffer").get("TFA_BUFFER_ID");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while adding tfaBufferRow :: " + var3.getMessage(), (Throwable)var3);
         return -1L;
      }
   }

   public static void processServerResponse(JSONObject response, JSONArray phaseObject, JSONObject request) {
      int iterator = 0;

      do {
         processServerResponse(response, phaseObject.getJSONObject(iterator), request);
      } while (phaseObject.length() >= ++iterator);
   }

   public static void processServerResponse(JSONObject response, JSONObject phaseObject, JSONObject request) {
      Object paramValue = getValueFromPath(response, phaseObject.getString("PATH"), phaseObject.getString("KEY"));
      request.put(phaseObject.getString("TRANSFORM_KEY"), paramValue);
   }

   public static Object getValueFromPath(JSONObject response, String path, String key) {
      String[] subPathArray = path.split("\\.");
      Object targetPath = response;

      for (String subPath : subPathArray) {
         if (JSONUtil.isJSONValid(targetPath.toString())) {
            targetPath = ((JSONObject)targetPath).get(subPath);
         }
      }

      return JSONUtil.isJSONValid(targetPath.toString()) ? ((JSONObject)targetPath).get(key) : null;
   }

   public static JSONObject getTFABuffer(Long bufferId) {
      try {
         Row tfaBufferRow = (Row)DBUtil.getRowFromTable("ADSCredentialTFABuffer", "TFA_BUFFER_ID", bufferId);
         return JSONUtil.rowToJSON(tfaBufferRow);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while getting TFA Buffer row for :: " + bufferId + " :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static void checkForError(JSONObject response) throws Exception {
      if (response.has("error_description")) {
         throw new Exception(response.getString("error_description"));
      }
   }

   public static void checkForError(JSONObject response, Long bufferId) throws Exception {
      try {
         checkForError(response);
      } catch (Exception var3) {
         clearBuffer(bufferId);
         throw var3;
      }
   }

   public static void clearBuffer() {
      try {
         Criteria bufferClearCriteria = new Criteria(
            Column.getColumn("ADSCredentialTFABuffer", "TFA_REQUEST_STATUS"),
            new Integer[]{ADSCredentialTFAConstants.ADSTFAStatus.FAILURE.getTfaStatus(), ADSCredentialTFAConstants.ADSTFAStatus.SUCCESS.getTfaStatus()},
            8
         );
         DBHandler.getPersistenceObject().delete(bufferClearCriteria);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while clearing TFA Buffer :: " + var1.getMessage(), (Throwable)var1);
      }
   }

   public static void clearBuffer(Long bufferId) {
      try {
         Criteria bufferClearCriteria = new Criteria(Column.getColumn("ADSCredentialTFABuffer", "TFA_BUFFER_ID"), bufferId, 0);
         DBHandler.getPersistenceObject().delete(bufferClearCriteria);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while clearing TFA Buffer :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static void clearSecureKeys(JSONObject bufferData) {
      for (String secureKey : SECURE_KEYS) {
         if (bufferData.has(secureKey)) {
            bufferData.remove(secureKey);
         }
      }
   }

   public static void clearSecureKeys(JSONObject bufferData, String key) {
      bufferData.remove(key);
   }

   public static void clearPhaseKeys(JSONObject bufferData, JSONObject phaseObject) {
      bufferData.remove(phaseObject.getString("TRANSFORM_KEY"));
   }

   public static JSONObject getTFAVerificationStatus(Long tfaBufferId) {
      return new JSONObject();
   }
}
