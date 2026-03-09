package com.zoho.waf.pii;

import java.util.Arrays;
import java.util.List;

public class PIIConstants {
   public static enum Category {
      IDENTITY("Identity"),
      PERSONAL("Personal"),
      ACCOUNT("Account"),
      INTERNET_AND_TELECOMMUNICATION("Internet_And_Telecommunication"),
      AUTHENTICATION_AND_AUTHORIZATION("Authentication_And_Authorization"),
      ZOHOPII("ZOHOPII"),
      FINANCIAL("Financial"),
      PLACE("Place"),
      EDUCATION_AND_WORK("Education_And_Work"),
      SOCIAL("Social"),
      MEDICAL("Medical"),
      DEVICE_INFORMATION("Device_Information"),
      OTHERS("Others");

      private String constant;

      private Category(String s) {
         this.constant = s;
      }

      public String value() {
         return this.constant;
      }

      public static List<PIIConstants.Category> getAllCategory() {
         return Arrays.asList(values());
      }

      // $VF: synthetic method
      private static PIIConstants.Category[] $values() {
         return new PIIConstants.Category[]{
            IDENTITY,
            PERSONAL,
            ACCOUNT,
            INTERNET_AND_TELECOMMUNICATION,
            AUTHENTICATION_AND_AUTHORIZATION,
            ZOHOPII,
            FINANCIAL,
            PLACE,
            EDUCATION_AND_WORK,
            SOCIAL,
            MEDICAL,
            DEVICE_INFORMATION,
            OTHERS
         };
      }
   }

   public static enum DetectionType {
      REGEX,
      ZLABPII,
      MACHINE_LEARNING,
      COMMON;

      public static List<PIIConstants.DetectionType> getAllDetectionTypes() {
         return Arrays.asList(REGEX, ZLABPII, MACHINE_LEARNING, COMMON);
      }

      // $VF: synthetic method
      private static PIIConstants.DetectionType[] $values() {
         return new PIIConstants.DetectionType[]{REGEX, ZLABPII, MACHINE_LEARNING, COMMON};
      }
   }

   public static enum JsonKeys {
      PII_DATA("PII_DATA"),
      CONFIDENCE_LEVEL("CONFIDENCE_LEVEL"),
      START_INDEX("START_INDEX"),
      END_INDEX("END_INDEX"),
      PII_CATEGORY("PII_CATEGORY"),
      SENSITIVITY_LEVEL("SENSITIVITY_LEVEL"),
      NAME("NAME"),
      DETECTED_PII("DETECTED_PII"),
      MASKED_DATA("MASKED_DATA"),
      DETECTION_TYPE("DETECTION_TYPE");

      String key;

      private JsonKeys(String key) {
         this.key = key;
      }

      public String value() {
         return this.key;
      }

      // $VF: synthetic method
      private static PIIConstants.JsonKeys[] $values() {
         return new PIIConstants.JsonKeys[]{
            PII_DATA, CONFIDENCE_LEVEL, START_INDEX, END_INDEX, PII_CATEGORY, SENSITIVITY_LEVEL, NAME, DETECTED_PII, MASKED_DATA, DETECTION_TYPE
         };
      }
   }

   public static enum ResultFormat {
      DISABLE,
      INDEX,
      NORMAL;

      // $VF: synthetic method
      private static PIIConstants.ResultFormat[] $values() {
         return new PIIConstants.ResultFormat[]{DISABLE, INDEX, NORMAL};
      }
   }

   public static enum Sensitivity {
      HIGH,
      MEDIUM,
      LOW;

      public static List<PIIConstants.Sensitivity> getAllSensitivities() {
         return Arrays.asList(HIGH, MEDIUM, LOW);
      }

      // $VF: synthetic method
      private static PIIConstants.Sensitivity[] $values() {
         return new PIIConstants.Sensitivity[]{HIGH, MEDIUM, LOW};
      }
   }
}
