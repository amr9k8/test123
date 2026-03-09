package com.adventnet.tools.update;

import com.adventnet.tools.update.installer.VersionChecker;
import com.adventnet.tools.update.installer.VersionProfile;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;

public class VersionComparator {
   private static String confProductName;
   private static String confProductVersion;
   private static XmlData xmlData;

   public static VersionComparator.VersionDiffType compareVersion(String oldVersion, String newVersion) {
      int compare = new VersionComparator.ComparatorInstance().compare(oldVersion, newVersion);
      switch (compare) {
         case -1:
            return VersionComparator.VersionDiffType.GREATER;
         case 1:
            return VersionComparator.VersionDiffType.LOWER;
         default:
            return VersionComparator.VersionDiffType.EQUAL;
      }
   }

   public static boolean isProductsCompatible(String existingPrdName, String existingPrdVersion, XmlData xmlData) {
      confProductName = existingPrdName;
      confProductVersion = existingPrdVersion;
      VersionComparator.xmlData = xmlData;
      String toUpgrade_PrdName = VersionComparator.xmlData.getProductName();
      String toUpgrade_PrdVersion = VersionComparator.xmlData.getProductVersion();
      ArrayList fcomp = VersionComparator.xmlData.getFeatureCompatibility();
      boolean pncheck = featureCheck(fcomp);
      if (pncheck) {
         return true;
      } else if (confProductName.equals(toUpgrade_PrdName) && confProductVersion.equals(toUpgrade_PrdVersion)) {
         boolean bool = checkProduct(fcomp, toUpgrade_PrdName, toUpgrade_PrdVersion);
         return !bool;
      } else {
         return false;
      }
   }

   private static boolean checkProduct(ArrayList al, String prdName, String prdVersion) {
      ArrayList list = al;
      if (al != null && !al.isEmpty()) {
         int size = al.size();

         for (int i = 0; i < size; i++) {
            FeatureCompInfo fpc = (FeatureCompInfo)list.get(i);
            String pName = fpc.getProductName();
            if (pName.equals(prdName)) {
               Object[] obj = fpc.getPrdVersionInfo();
               if (obj == null) {
                  return false;
               }

               int s = obj.length;

               for (int j = 0; j < s; j++) {
                  FeaturePrdVersionInfo fc = (FeaturePrdVersionInfo)obj[j];
                  String pVersion = fc.getProductVersion();
                  if (pVersion.equals(prdVersion)) {
                     return true;
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean featureCheck(ArrayList al) {
      ArrayList list = al;
      if (al != null && !al.isEmpty()) {
         int size = al.size();

         for (int i = 0; i < size; i++) {
            FeatureCompInfo fpc = (FeatureCompInfo)list.get(i);
            String pName = fpc.getProductName();
            if (pName.equals(confProductName)) {
               return productVersionCheck(fpc);
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static boolean productVersionCheck(FeatureCompInfo fcomp) {
      Object[] obj = fcomp.getPrdVersionInfo();
      if (obj == null) {
         return true;
      } else {
         int s = obj.length;
         if (s == 0) {
            return true;
         } else {
            for (int j = 0; j < s; j++) {
               FeaturePrdVersionInfo fc = (FeaturePrdVersionInfo)obj[j];
               String pVersion = fc.getProductVersion();
               if (pVersion.equals(confProductVersion)) {
                  return productFeatureCheck(fc);
               }
            }

            return false;
         }
      }
   }

   private static boolean productFeatureCheck(FeaturePrdVersionInfo fcheck) {
      FeatureVersionComp fvc = fcheck.getFeatureVersionComp();
      if (fvc == null) {
         return true;
      } else {
         String patchVersion = fvc.getCompPatchVersion();
         String patchOption = fvc.getCompPatchOption();
         if (patchVersion != null && patchOption != null) {
            boolean patchComp = checkForPatchComp(patchVersion, patchOption);
            if (!patchComp) {
               return false;
            }
         }

         String type = xmlData.getPatchType();
         if (type != null && type.equals("FP")) {
            String[] verr = fvc.getVersions();

            for (int i = 0; i < verr.length; i += 3) {
               String featureName = verr[i];
               String featureOption = verr[i + 1];
               String featureValue = verr[i + 2];
               boolean featureComp = checkForFeatureComp(featureName, featureOption, featureValue);
               if (!featureComp) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   private static boolean checkForPatchComp(String patchVersion, String patchOption) {
      VersionProfile vprofile = VersionProfile.getInstance();
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      String[] versionArray = null;
      if (new File(specsPath).exists()) {
         vprofile.readDocument(specsPath, false, false);
         versionArray = vprofile.getTheVersions();
      }

      if (versionArray == null) {
         return false;
      } else {
         int trunlen = versionArray.length;
         String[] trunVersionArray = new String[0];
         String prdVerCheck1 = confProductName + "-" + confProductVersion + "-SP-";
         prdVerCheck1 = prdVerCheck1.replace(' ', '_');
         String prdVerCheck2 = confProductName + "-" + confProductVersion + "-ServicePack-";
         prdVerCheck2 = prdVerCheck2.replace(' ', '_');

         for (int l = 0; l < trunlen; l++) {
            String installedVersion = versionArray[l];
            if (installedVersion.startsWith(prdVerCheck1) || installedVersion.startsWith(prdVerCheck2)) {
               String patch = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
               int leng = trunVersionArray.length;
               String[] tmp = new String[leng + 1];
               System.arraycopy(trunVersionArray, 0, tmp, 0, leng);
               tmp[leng] = patch;
               trunVersionArray = tmp;
            }
         }

         VersionChecker vChecker = new VersionChecker();
         int opt = CommonUtil.parseOption(patchOption);
         return vChecker.checkVersionCompatible(patchVersion, trunVersionArray, opt);
      }
   }

   private static boolean checkForFeatureComp(String featureName, String featureOption, String featureValue) {
      VersionProfile vprofile = VersionProfile.getInstance();
      String specsPath = UpdateManagerUtil.getHomeDirectory() + File.separator + "Patch" + File.separator + "specs.xml";
      String[] versionArray = null;
      if (new File(specsPath).exists()) {
         vprofile.readDocument(specsPath, false, false);
         versionArray = vprofile.getTheFPVersions();
      }

      if (versionArray == null) {
         return false;
      } else {
         int trunlen = versionArray.length;
         String[] trunVersionArray = new String[0];
         String prdVerCheck1 = confProductName + "-" + confProductVersion + "-" + featureName + "-FP-";
         prdVerCheck1 = prdVerCheck1.replace(' ', '_');
         String prdVerCheck2 = confProductName + "-" + confProductVersion + "-" + featureName + "-FeaturePack-";
         prdVerCheck2 = prdVerCheck2.replace(' ', '_');

         for (int l = 0; l < trunlen; l++) {
            String installedVersion = versionArray[l];
            if (installedVersion.startsWith(prdVerCheck1) || installedVersion.startsWith(prdVerCheck2)) {
               String patch = installedVersion.substring(installedVersion.lastIndexOf("-") + 1);
               int leng = trunVersionArray.length;
               String[] tmp = new String[leng + 1];
               System.arraycopy(trunVersionArray, 0, tmp, 0, leng);
               tmp[leng] = patch;
               trunVersionArray = tmp;
            }
         }

         VersionChecker vChecker = new VersionChecker();
         int opt = CommonUtil.parseOption(featureOption);
         return vChecker.checkVersionCompatible(featureValue, trunVersionArray, opt);
      }
   }

   public static class ComparatorInstance implements Comparator<String> {
      public int compare(String oldVersion, String newVersion) {
         String[] oldVer = oldVersion.split("\\.");
         String[] newVer = newVersion.split("\\.");
         int length = Math.max(oldVer.length, newVer.length);

         for (int i = 0; i < length; i++) {
            int leftValue = i < oldVer.length ? Integer.valueOf(oldVer[i]) : 0;
            int rightValue = i < newVer.length ? Integer.valueOf(newVer[i]) : 0;
            if (leftValue < rightValue) {
               return -1;
            }

            if (leftValue > rightValue) {
               return 1;
            }
         }

         return 0;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compare(Object x0, Object x1) {
         return this.compare((String)x0, (String)x1);
      }
   }

   public static enum VersionDiffType {
      GREATER,
      LOWER,
      EQUAL;
   }
}
