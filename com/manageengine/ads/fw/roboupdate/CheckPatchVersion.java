package com.manageengine.ads.fw.roboupdate;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CheckPatchVersion {
   JSONObject proxySettings = null;
   Properties latestPatchDetailsForDownload = null;
   List<Properties> availablePatchDetailList = new ArrayList<>();
   String downloadCountExceededBuildNo = null;
   private Logger logger = Logger.getLogger("ADSLogger");

   public void setProxy(JSONObject proxySettings) {
      this.proxySettings = proxySettings;
   }

   public boolean isPatchAvailableForDownload(String productName) throws Exception {
      String creatorURL = null;

      try {
         creatorURL = RoboUpdateUtil.getRUMParam();
         String patchString = CreatorV2API.processURL(creatorURL, "GET");
         if (patchString == null) {
            throw new Exception("Patch String is null");
         }

         this.updatePatchDetail(creatorURL, patchString);
      } catch (Exception var4) {
         this.logger.log(Level.INFO, "Error in checking for a new patch" + var4.getMessage());
         throw var4;
      }

      return this.availablePatchDetailList != null && !this.availablePatchDetailList.isEmpty();
   }

   public Properties getLatestPatchDetails() {
      return this.getLatestPatchDetails(false);
   }

   public Properties getLatestPatchDetails(Boolean skipReadyForUpdate) {
      return RoboUpdateUtil.getLatestPatchDetails(CommonUtil.getProductName(), skipReadyForUpdate);
   }

   public Properties getLatestPatchDetailsForDownload() {
      return this.latestPatchDetailsForDownload;
   }

   public List<Properties> getPatchList() {
      List<Properties> availablePatchDetailToDownload = new ArrayList<>();

      for (Properties patch : this.availablePatchDetailList) {
         if (availablePatchDetailToDownload.size() > 0) {
            boolean isAdded = false;
            String baseBuild = String.valueOf(patch.get("BASE_BUILD"));

            for (Properties availablePatch : availablePatchDetailToDownload) {
               String availableBaseBuild = String.valueOf(availablePatch.get("BASE_BUILD"));
               if (availableBaseBuild.equals(baseBuild)) {
                  Long buildNo = Long.parseLong(String.valueOf(patch.get("BUILD_NO")));
                  Long availableBuildNo = Long.parseLong(String.valueOf(availablePatch.get("BUILD_NO")));
                  if (availableBuildNo < buildNo) {
                     availablePatchDetailToDownload.remove(availablePatch);
                     availablePatchDetailToDownload.add(patch);
                     isAdded = true;
                     break;
                  }
               }
            }

            if (!isAdded) {
               availablePatchDetailToDownload.add(patch);
            }
         } else {
            availablePatchDetailToDownload.add(patch);
         }
      }

      return availablePatchDetailToDownload;
   }

   public void updatePatchDetail(String creatorURL, String patchString) {
      String productName = CommonUtil.getProductName();
      List<Properties> patchListFromCreator = RoboUpdateUtil.parseCreatorList(creatorURL, patchString);
      long latestPatchFromDB = RoboUpdateUtil.getLatestPatchBuild(productName);
      long latestPatchBuildNo = latestPatchFromDB != 0L ? latestPatchFromDB : Long.parseLong(CommonUtil.getBuildNumber(true));

      for (Properties patch : patchListFromCreator) {
         long maxCount = Long.parseLong(patch.getProperty("DOWNLOAD_LIMIT"));
         long downloadedCount = Long.parseLong(patch.getProperty("DOWNLOADED_COUNT"));
         long patchBuildNo = Long.parseLong(patch.getProperty("BUILD_NO"));
         long patchBaseBuild = Long.parseLong(patch.getProperty("BASE_BUILD"));
         boolean isLicensedUser = false;
         if (CreatorCriteriaUtil.isLicensedUser()) {
            maxCount = Long.parseLong(patch.getProperty("CX_DOWNLOAD_LIMIT"));
            downloadedCount = Long.parseLong(patch.getProperty("CX_DOWNLOADED_COUNT"));
            isLicensedUser = true;
         }

         patch.setProperty("IS_LICENSED_USER", String.valueOf(isLicensedUser));
         if (!this.isPatchAlreadyExists(patch) && patchBaseBuild <= latestPatchBuildNo && latestPatchBuildNo < patchBuildNo) {
            if (maxCount == 0L || downloadedCount < maxCount) {
               this.availablePatchDetailList.add(patch);
               this.latestPatchDetailsForDownload = patch;
               latestPatchBuildNo = patchBuildNo;
               this.downloadCountExceededBuildNo = null;
            } else if (this.getLatestPatchDetailsForDownload() == null || this.getLatestPatchDetailsForDownload().isEmpty()) {
               this.downloadCountExceededBuildNo = patch.getProperty("BUILD_NO");
            }
         }
      }
   }

   private boolean isPatchAlreadyExists(Properties patchDetails) {
      String productName = CommonUtil.getProductName();
      long buildNo = Long.parseLong(patchDetails.getProperty("BUILD_NO"));
      List<String> existingPatchBuild = RoboUpdateUtil.getExistingPatchBuild(productName);
      Hashtable<String, Long> hash = RoboUpdateUtil.getExistingBaseVsPatchBuild(productName);
      long patchForBaseBuild = hash.get(patchDetails.getProperty("BASE_BUILD")) != null ? hash.get(patchDetails.getProperty("BASE_BUILD")) : 0L;
      return existingPatchBuild.contains(buildNo) || patchForBaseBuild >= buildNo;
   }

   public Boolean isUpdatePending(Long buildNo) {
      Boolean isApplied = true;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSRUMProcessAudit"));
         Criteria cri = new Criteria(Column.getColumn("ADSRUMProcessAudit", "BUILD_NO"), buildNo, 5);
         sq.setCriteria(cri);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("ADSRUMProcessAudit", "UPDATED_TIME"), false));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("ADSRUMProcessAudit");
            isApplied = (Boolean)row.get("STATUS");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         this.logger.log(Level.INFO, "Error while trying to find " + buildNo + " PPM was applied sucessfully. " + var7.getMessage());
      }

      return !isApplied;
   }

   public boolean isDownloadCountExceeded() {
      return this.downloadCountExceededBuildNo != null && !this.downloadCountExceededBuildNo.isEmpty();
   }
}
