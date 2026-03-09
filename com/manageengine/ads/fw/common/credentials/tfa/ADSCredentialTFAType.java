package com.manageengine.ads.fw.common.credentials.tfa;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSCredentialTFAType implements Serializable {
   private static final Logger LOGGER = Logger.getLogger(ADSCredentialTFAType.class.getName());
   Long tfaId;
   String tfaTypeName;
   String tfaVerifierImpl;
   String tfaClientIdentifierExpression;
   JSONObject parsedPhaseExpression;

   public Long getTFAId() {
      return this.tfaId;
   }

   public String getTFATypeName() {
      return this.tfaTypeName;
   }

   public String getTFAVerifierImpl() {
      return this.tfaVerifierImpl;
   }

   public String getTFAClientIdentifierExpression() {
      return this.tfaClientIdentifierExpression;
   }

   public JSONObject getParsedPhaseExpression() {
      return this.parsedPhaseExpression;
   }

   public ADSCredentialTFAType(Long tfaId, String tfaTypeName, String tfaVerifierImpl, String tfaClientIdentifierExpression) {
      this.tfaId = tfaId;
      this.tfaTypeName = tfaTypeName;
      this.tfaVerifierImpl = tfaVerifierImpl;
      this.tfaClientIdentifierExpression = tfaClientIdentifierExpression;
   }

   public ADSCredentialTFAType(Long tfaId, String clientIdentifierExpression) {
      try {
         Row tfaTypeRow = (Row)DBUtil.getRowFromTable("ADSCredentialTFAVerification", "TFA_AUTH_ID", tfaId);
         this.loadBeanDetails(tfaTypeRow);
         this.tfaClientIdentifierExpression = clientIdentifierExpression;
         this.parseClientIdentifierExp();
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception occurred while getting TFA Type Row :: " + var4.getMessage(), (Throwable)var4);
         throw new RuntimeException(var4.getMessage());
      }
   }

   public ADSCredentialTFAType(Row row, String clientIdentifierExpression) {
      try {
         this.tfaClientIdentifierExpression = clientIdentifierExpression;
         this.loadBeanDetails(row);
         this.parseClientIdentifierExp();
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception occurred while parsing client identifier expression :: " + var4.getMessage(), (Throwable)var4);
         throw new RuntimeException(var4.getMessage());
      }
   }

   private void loadBeanDetails(Row tfaTypeRow) {
      this.tfaId = (Long)tfaTypeRow.get("TFA_AUTH_ID");
      this.tfaTypeName = (String)tfaTypeRow.get("TFA_AUTH_NAME");
      this.tfaVerifierImpl = (String)tfaTypeRow.get("TFA_AUTH_IMPL");
   }

   private void parseClientIdentifierExp() throws Exception {
      if (this.tfaClientIdentifierExpression != null) {
         JSONObject phaseExpObject = new JSONObject();
         ADSCredentialTFAConstants.ADSTFAPhase phaseType = null;
         String[] phaseSplits = this.tfaClientIdentifierExpression.split(",");

         for (String phase : phaseSplits) {
            phase = phase.replaceAll("[{}]", "");
            String[] phaseExpSplits = phase.split(",");
            JSONArray phaseObjectArray = new JSONArray();

            for (String phaseExpSplit : phaseExpSplits) {
               String[] phaseExp = phaseExpSplit.split(":");
               phaseType = ADSCredentialTFAConstants.ADSTFAPhase.getTFAPhase(Integer.parseInt(phaseExp[0]));
               JSONObject phaseObject = new JSONObject();
               phaseObject.put("PHASE_TYPE", phaseExp[0]);
               phaseObject.put("PATH", phaseExp[1]);
               phaseObject.put("KEY", phaseExp[2]);
               phaseObject.put("TRANSFORM_KEY", phaseExp[3]);
               phaseObjectArray.put(phaseObject);
            }

            phaseExpObject.put(phaseType.getPhaseTypeName(), phaseObjectArray);
         }

         this.parsedPhaseExpression = phaseExpObject;
      }
   }
}
