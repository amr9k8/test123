package com.adventnet.iam.security.antivirus;

import com.adventnet.iam.security.SecurityFilterProperties;
import com.zoho.waf.api.ma.FileScanResult.Status;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareScanner;
import java.io.File;
import java.io.InputStream;

@Deprecated
public class Agent {
   @Deprecated
   public static boolean scan(File file, SecurityFilterProperties config) {
      return ZohoMalwareScanner.scanForFile(file, config.getZohoMalwareConfig()).status() == Status.MALWARE_DETECTED;
   }

   @Deprecated
   public static boolean scanForFileByte(byte[] bytes, SecurityFilterProperties config) {
      return ZohoMalwareScanner.scanForByte(bytes, config.getZohoMalwareConfig()).status() == Status.MALWARE_DETECTED;
   }

   @Deprecated
   public static boolean nonPersistentScan(File file, SecurityFilterProperties config) {
      return ZohoMalwareScanner.nonPersistentScanForFile(file, config.getZohoMalwareConfig()).status() == Status.MALWARE_DETECTED;
   }

   @Deprecated
   public static boolean nonPersistentScanForByte(byte[] bytes, SecurityFilterProperties config) {
      return ZohoMalwareScanner.nonPersistentScanForByte(bytes, config.getZohoMalwareConfig()).status() == Status.MALWARE_DETECTED;
   }

   @Deprecated
   public static boolean nonPersistentStreamScan(InputStream fileStream, SecurityFilterProperties config) {
      return ZohoMalwareScanner.nonPersistentStreamScan(fileStream, config.getZohoMalwareConfig()).status() == Status.MALWARE_DETECTED;
   }
}
