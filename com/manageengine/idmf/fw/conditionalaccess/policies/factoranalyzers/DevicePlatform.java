package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

class DevicePlatform {
   private String platformType;
   private String platformDisplayName;
   private Pattern platformTypePattern;
   private Pattern osTypePattern;
   private Pattern userAgentPattern;
   private static Logger logger = Logger.getLogger(DevicePlatform.class.getName());

   DevicePlatform(String platformType, String platformDisplayName, String platformTypePattern, String osTypePattern, String userAgentPattern) {
      this.platformType = platformType;
      this.platformDisplayName = platformDisplayName;
      if (platformTypePattern != null) {
         this.platformTypePattern = Pattern.compile(platformTypePattern);
      }

      if (osTypePattern != null) {
         this.osTypePattern = Pattern.compile(osTypePattern);
      }

      if (userAgentPattern != null) {
         this.userAgentPattern = Pattern.compile(userAgentPattern);
      }
   }

   public boolean isPlatformMatches(String deviceType, String osType) {
      return this.platformTypePattern != null
         && this.platformTypePattern.matcher(deviceType).find()
         && (this.osTypePattern == null || this.osTypePattern.matcher(osType).find());
   }

   public boolean isUserAgentMatches(String userAgent) {
      return this.userAgentPattern != null && this.userAgentPattern.matcher(userAgent).find();
   }

   public String getPlatformType() {
      return this.platformType;
   }

   public String getPlatformDisplayName() {
      return this.platformDisplayName;
   }

   public static List<DevicePlatform> getDevicePlatformsForDisplay() {
      return getDevicePlatforms("DISPLAY_PRIORITY");
   }

   public static List<DevicePlatform> getDevicePlatformsForMatching() {
      return getDevicePlatforms("MATCHING_PRIORITY");
   }

   private static List<DevicePlatform> getDevicePlatforms(String sortColumnName) {
      List<DevicePlatform> devicePlatforms = new ArrayList<>();

      try {
         DataObject dataObject = DBUtil.getDataObject("IDMFConditionalAccessDevicePlatforms", null, null);
         dataObject.sortRows(
            "IDMFConditionalAccessDevicePlatforms", new SortColumn[]{new SortColumn("IDMFConditionalAccessDevicePlatforms", sortColumnName, true)}
         );
         Iterator platformsIterator = dataObject.getRows("IDMFConditionalAccessDevicePlatforms");

         while (platformsIterator.hasNext()) {
            Row platformRow = (Row)platformsIterator.next();
            String platformType = (String)platformRow.get("PLATFORM_TYPE");
            String platformDisplayName = (String)platformRow.get("PLATFORM_DISPLAY_NAME");
            String platformTypePattern = (String)platformRow.get("PLATFORM_TYPE_PATTERN");
            String osTypePattern = (String)platformRow.get("OS_TYPE_PATTERN");
            String userAgentPattern = (String)platformRow.get("CUSTOM_UA_PATTERN");
            DevicePlatform platform = new DevicePlatform(platformType, platformDisplayName, platformTypePattern, osTypePattern, userAgentPattern);
            devicePlatforms.add(platform);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error in getting device platforms", (Throwable)var11);
      }

      return devicePlatforms;
   }
}
