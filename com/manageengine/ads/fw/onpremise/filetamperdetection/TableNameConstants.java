package com.manageengine.ads.fw.onpremise.filetamperdetection;

public class TableNameConstants {
   public static final class FwFileTamperDetectionNotifyUsers {
      public static final String TABLE = "FwFileTamperDetectionNotifyUsers";
      public static final String ID = "ID";
      public static final String CLIENT_VALUE = "CLIENT_VALUE";
      public static final String SERVER_VALUE = "SERVER_VALUE";
      public static final String IS_ENABLED = "IS_ENABLED";
   }

   public static final class FwFileTamperDetectionParams {
      public static final String TABLE = "FwFileTamperDetectionParams";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String PARAM_VALUE = "PARAM_VALUE";
   }

   public static final class FwFileTamperedAudit {
      public static final String TABLE = "FwFileTamperDetectionAudit";
      public static final String ID = "ID";
      public static final String FILE_PATH = "FILE_PATH";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String TAMPERED_CHECKSUM = "TAMPERED_CHECKSUM";
      public static final String EXPECTED_CHECKSUM = "EXPECTED_CHECKSUM";
      public static final String FILE_SIZE = "FILE_SIZE";
      public static final String IS_CUSTOM_FILE = "IS_CUSTOM_FILE";
      public static final String IS_TAMPERED = "IS_TAMPERED";
      public static final String SCANNED_TIME = "SCANNED_TIME";
   }

   public static final class FwMonitoredFiles {
      public static final String TABLE = "FwFileTamperDetectionMonitoredFiles";
      public static final String ID = "ID";
      public static final String FILE_ID = "FILE_ID";
      public static final String IS_TAMPERED = "IS_TAMPERED";
      public static final String CURRENT_CHECKSUM = "CURRENT_CHECKSUM";
      public static final String CURRENT_FILE_SIZE = "CURRENT_FILE_SIZE";
   }

   public static final class FwSecondaryWhitelistedFiles {
      public static final String TABLE = "FwFileTamperDetectionSecondaryWhitelistedFiles";
      public static final String ID = "ID";
      public static final String FILE_ID = "FILE_ID";
      public static final String CHECKSUM = "CHECKSUM";
   }

   public static final class FwWhitelistedFiles {
      public static final String TABLE = "FwFileTamperDetectionWhitelistedFiles";
      public static final String FILE_ID = "FILE_ID";
      public static final String FILE_PATH = "FILE_PATH";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String CHECKSUM = "CHECKSUM";
      public static final String FILE_SIZE = "FILE_SIZE";
      public static final String IS_CUSTOM_FILE = "IS_CUSTOM_FILE";
      public static final String IS_SCAN_ENABLED = "IS_SCAN_ENABLED";
   }
}
