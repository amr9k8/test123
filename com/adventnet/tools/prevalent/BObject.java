package com.adventnet.tools.prevalent;

import java.io.Serializable;
import java.util.HashMap;

public class BObject implements Serializable {
   private static final long serialVersionUID = 3487495895819111L;
   private HashMap versionMap = null;
   private HashMap productMap = null;
   private int[] productName = null;
   private int[] productVersion = null;
   private int[] backwardState = null;
   private int[] bundleNativeFiles = null;
   private int[] isTrialMacBased = null;
   private int[] allowFreeAfterExpiry = null;
   private int[] oneTimeStandardEval = null;
   private int[] isAgreementHide = null;
   private int[] mandatoryMacLicense = null;

   public BObject(int[] name, int[] version, HashMap versionMap, HashMap product) {
      this.productName = name;
      this.productVersion = version;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(int[] name, int[] version, int[] backward, HashMap versionMap, HashMap product) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(int[] name, int[] version, int[] backward, int[] nativeFiles, HashMap versionMap, HashMap product) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.bundleNativeFiles = nativeFiles;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(int[] name, int[] version, int[] backward, int[] nativeFiles, int[] macTrial, HashMap versionMap, HashMap product) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.bundleNativeFiles = nativeFiles;
      this.isTrialMacBased = macTrial;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(int[] name, int[] version, int[] backward, int[] nativeFiles, int[] macTrial, int[] allowFree, HashMap versionMap, HashMap product) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.bundleNativeFiles = nativeFiles;
      this.isTrialMacBased = macTrial;
      this.allowFreeAfterExpiry = allowFree;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(
      int[] name, int[] version, int[] backward, int[] nativeFiles, int[] macTrial, int[] allowFree, int[] oneTimeEval, HashMap versionMap, HashMap product
   ) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.bundleNativeFiles = nativeFiles;
      this.isTrialMacBased = macTrial;
      this.allowFreeAfterExpiry = allowFree;
      this.oneTimeStandardEval = oneTimeEval;
      this.versionMap = versionMap;
      this.productMap = product;
   }

   public BObject(
      int[] name,
      int[] version,
      int[] backward,
      int[] nativeFiles,
      int[] macTrial,
      int[] allowFree,
      int[] oneTimeEval,
      HashMap versionMap,
      HashMap product,
      int[] agreementHide,
      int[] macbasedLicense
   ) {
      this.productName = name;
      this.productVersion = version;
      this.backwardState = backward;
      this.bundleNativeFiles = nativeFiles;
      this.isTrialMacBased = macTrial;
      this.allowFreeAfterExpiry = allowFree;
      this.oneTimeStandardEval = oneTimeEval;
      this.versionMap = versionMap;
      this.productMap = product;
      this.isAgreementHide = agreementHide;
      this.mandatoryMacLicense = macbasedLicense;
   }

   public int[] getProductName() {
      return this.productName;
   }

   public int[] getProductVersion() {
      return this.productVersion;
   }

   public void setProductName(String product) {
      if (product != null) {
         this.productName = Encode.shiftBytes(product);
      }
   }

   public void setProductVersion(String version) {
      if (version != null) {
         this.productVersion = Encode.shiftBytes(version);
      }
   }

   public int[] getBackwardState() {
      return this.backwardState;
   }

   public int[] getNativeFilesState() {
      return this.bundleNativeFiles;
   }

   public int[] isTrialMacBased() {
      return this.isTrialMacBased;
   }

   public int[] allowFreeAfterExpiry() {
      return this.allowFreeAfterExpiry;
   }

   public int[] oneTimeStandardEval() {
      return this.oneTimeStandardEval;
   }

   public int[] isAgreementHide() {
      return this.isAgreementHide;
   }

   public int[] mandatoryMacLicense() {
      return this.mandatoryMacLicense;
   }

   public Product getSupportedProduct(String version, String type) {
      String str = version + "_" + type;
      Version ver = (Version)this.versionMap.get(str);
      if (ver == null) {
         return null;
      } else {
         int[] id = ver.getID();
         char[] ch = Encode.revShiftBytes(id);
         String product = new String(ch);
         return (Product)this.productMap.get(product);
      }
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("\n\nProduct Name  : " + new String(Encode.revShiftBytes(this.productName)));
      buf.append("\nProduct Version : " + new String(Encode.revShiftBytes(this.productVersion)));
      if (this.backwardState != null) {
         buf.append("\nBackward State  : " + new String(Encode.revShiftBytes(this.backwardState)));
      } else {
         buf.append("\nBackward State  : " + this.backwardState);
      }

      if (this.bundleNativeFiles != null) {
         buf.append("\nIs Native Files bundled : " + new String(Encode.revShiftBytes(this.bundleNativeFiles)));
      } else {
         buf.append("\nIs Native Files bundled : " + this.bundleNativeFiles);
      }

      if (this.isTrialMacBased != null) {
         buf.append("\nIs Mac Based Trial: " + new String(Encode.revShiftBytes(this.isTrialMacBased)));
      } else {
         buf.append("\nIs Mac Based Trial: " + this.isTrialMacBased);
      }

      if (this.allowFreeAfterExpiry != null) {
         buf.append("\nAllow Free after expiry: " + new String(Encode.revShiftBytes(this.allowFreeAfterExpiry)));
      } else {
         buf.append("\nAllow Free after expiry: " + this.allowFreeAfterExpiry);
      }

      if (this.oneTimeStandardEval != null) {
         buf.append("\nAllow Standard Evaluation only once: " + new String(Encode.revShiftBytes(this.oneTimeStandardEval)));
      } else {
         buf.append("\nAllow Standard Evaluation only once: " + this.oneTimeStandardEval);
      }

      if (this.isAgreementHide != null) {
         buf.append("\nAgreement panel hide: " + new String(Encode.revShiftBytes(this.isAgreementHide)));
      } else {
         buf.append("\nAgreement panel hide: " + this.isAgreementHide);
      }

      if (this.mandatoryMacLicense != null) {
         buf.append("\nMandatory Mac Based License: " + new String(Encode.revShiftBytes(this.mandatoryMacLicense)));
      } else {
         buf.append("\nMandatory Man Based License: " + this.mandatoryMacLicense);
      }

      for (Version ver : this.versionMap.values()) {
         buf.append("\n" + ver);
      }

      for (Product pro : this.productMap.values()) {
         buf.append("\n" + pro);
      }

      return buf.toString();
   }
}
