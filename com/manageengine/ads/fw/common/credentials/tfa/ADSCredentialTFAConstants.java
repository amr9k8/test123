package com.manageengine.ads.fw.common.credentials.tfa;

import java.util.HashMap;
import java.util.Map;

public class ADSCredentialTFAConstants {
   public static final String PHASE_TYPE = "PHASE_TYPE";
   public static final String PATH = "PATH";
   public static final String KEY = "KEY";
   public static final String TRANSFORM_KEY = "TRANSFORM_KEY";

   public static enum ADSTFAPhase {
      TFA_REQUEST(0, "TFA_REQUEST"),
      TFA_RESPONSE(1, "TFA_RESPONSE"),
      SERVER_RESPONSE(2, "SERVER_RESPONSE");

      private final Integer phaseType;
      private final String phaseTypeName;
      private static final Map<Integer, ADSCredentialTFAConstants.ADSTFAPhase> LOOKUP = new HashMap<>();

      private ADSTFAPhase(Integer phaseType, String phaseTypeName) {
         this.phaseType = phaseType;
         this.phaseTypeName = phaseTypeName;
      }

      public Integer getPhaseType() {
         return this.phaseType;
      }

      public String getPhaseTypeName() {
         return this.phaseTypeName;
      }

      public static ADSCredentialTFAConstants.ADSTFAPhase getTFAPhase(Integer tfaPhaseId) throws Exception {
         ADSCredentialTFAConstants.ADSTFAPhase tfaPhase = LOOKUP.get(tfaPhaseId);
         if (tfaPhase == null) {
            throw new Exception("No Phase found");
         } else {
            return tfaPhase;
         }
      }

      @Override
      public String toString() {
         return this.getPhaseTypeName();
      }

      static {
         for (ADSCredentialTFAConstants.ADSTFAPhase tfaPhase : values()) {
            LOOKUP.put(tfaPhase.getPhaseType(), tfaPhase);
         }
      }
   }

   public static enum ADSTFAStatus {
      PENDING(0, "PENDING"),
      SUCCESS(1, "SUCCESS"),
      FAILURE(2, "FAILURE");

      private final Integer tfaStatus;
      private final String tfaStatusName;
      private static final Map<Integer, ADSCredentialTFAConstants.ADSTFAStatus> LOOKUP = new HashMap<>();

      private ADSTFAStatus(Integer tfaStatus, String tfaStatusName) {
         this.tfaStatus = tfaStatus;
         this.tfaStatusName = tfaStatusName;
      }

      public Integer getTfaStatus() {
         return this.tfaStatus;
      }

      public String getTfaStatusName() {
         return this.tfaStatusName;
      }

      public static ADSCredentialTFAConstants.ADSTFAStatus getOAuthType(Integer oauthType) throws Exception {
         ADSCredentialTFAConstants.ADSTFAStatus adstfaStatus = LOOKUP.get(oauthType);
         if (adstfaStatus == null) {
            throw new Exception("No Status found");
         } else {
            return adstfaStatus;
         }
      }

      @Override
      public String toString() {
         return this.getTfaStatusName();
      }

      static {
         for (ADSCredentialTFAConstants.ADSTFAStatus tfaStatus : values()) {
            LOOKUP.put(tfaStatus.getTfaStatus(), tfaStatus);
         }
      }
   }
}
