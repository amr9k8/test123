package com.zoho.waf.api.ma.client.icap;

public interface IcapAvConfiguration {
   default int getPort() {
      return 1344;
   }

   String getHost();

   String getService();

   default Integer getPreviewSize() {
      return null;
   }

   default boolean isPreviewModeSupported() {
      return false;
   }

   default IcapAvConfiguration.Vendor getVendorName() {
      return IcapAvConfiguration.Vendor.UNKNOWN_VENDOR;
   }

   default int getReadTimeout() {
      return 60000;
   }

   public static enum Vendor {
      BITDEFENDER_SECURIY_FOR_STORAGE("BitDefender Security For Storage"),
      ESET_FILE_SECURITY("ESET File Security"),
      ESET_GATEWAY_SECURITY("ESET Gateway Security"),
      KASPERSKY_SECURITY_FOR_WINDOWS_SERVER("Kaspersky Security for Windows Server"),
      MCAFEE_VIRUSSCAN_ENTERPRISE_FOR_STORAGE("McAfee VirusScan Enterprise for Storage"),
      MCAFEE_WEB_GATEWAY("McAfee Web GateWay"),
      SYMANTEC_PROTECTION_ENGINE_FOR_CLOUD("Symantec Protection Engine For Cloud"),
      CLAM_AV_WITH_SQUID("ClamAV with Squid"),
      UNKNOWN_VENDOR("Unknow vendor");

      private String vendorName;

      private Vendor(String vendorName) {
         this.vendorName = vendorName;
      }

      public String value() {
         return this.vendorName;
      }

      // $VF: synthetic method
      private static IcapAvConfiguration.Vendor[] $values() {
         return new IcapAvConfiguration.Vendor[]{
            BITDEFENDER_SECURIY_FOR_STORAGE,
            ESET_FILE_SECURITY,
            ESET_GATEWAY_SECURITY,
            KASPERSKY_SECURITY_FOR_WINDOWS_SERVER,
            MCAFEE_VIRUSSCAN_ENTERPRISE_FOR_STORAGE,
            MCAFEE_WEB_GATEWAY,
            SYMANTEC_PROTECTION_ENGINE_FOR_CLOUD,
            CLAM_AV_WITH_SQUID,
            UNKNOWN_VENDOR
         };
      }
   }
}
