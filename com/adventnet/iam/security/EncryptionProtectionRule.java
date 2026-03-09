package com.adventnet.iam.security;

import java.util.logging.Logger;
import org.w3c.dom.Element;

public class EncryptionProtectionRule {
   private static final Logger LOGGER = Logger.getLogger(EncryptionProtectionRule.class.getName());
   private String name;
   private EncryptionProvider encryptionProvider;
   private String algorithm;
   private int size = -1;
   private String mode;
   private String scope;
   private String paddingAlgorithm;
   private static final String DELIMITER = "/";
   private EncryptedValueRule encryptedValueRule;

   public EncryptionProtectionRule(Element element) throws Exception {
      this.name = element.getAttribute("name");
      String provider = element.getAttribute("provider");
      if (provider != null) {
         ClassLoader cl = Thread.currentThread().getContextClassLoader();
         this.encryptionProvider = (EncryptionProvider)cl.loadClass(provider).newInstance();
      }

      String scope = element.getAttribute("scope");
      if (SecurityUtil.isValid(scope)) {
         this.scope = scope;
         String algorithm = element.getAttribute("algorithm");
         if (SecurityUtil.isValid(algorithm)) {
            this.algorithm = algorithm;
         }

         String size = element.getAttribute("size");
         if (SecurityUtil.isValid(size)) {
            this.size = Integer.parseInt(size);
         }

         String mode = element.getAttribute("mode");
         if (SecurityUtil.isValid(mode)) {
            this.mode = mode;
         }

         String paddingAlgorithm = element.getAttribute("padding");
         if (SecurityUtil.isValid(paddingAlgorithm)) {
            this.paddingAlgorithm = paddingAlgorithm;
         }

         Element encryptedValueElem = RuleSetParser.getFirstChildNodeByTagName(element, "encrypted-value");
         if (encryptedValueElem != null) {
            this.encryptedValueRule = new EncryptedValueRule(encryptedValueElem);
         }
      } else {
         throw new RuntimeException("scope must be defined in '<encrytion-protection ../>' rule :: " + this.toString());
      }
   }

   public String getName() {
      return this.name;
   }

   public EncryptionProvider getEncryptionProvider() {
      return this.encryptionProvider;
   }

   public int getSize() {
      return this.size;
   }

   public String getAlgorithm() {
      return this.algorithm;
   }

   public String getScope() {
      return this.scope;
   }

   public String getPaddingAlgorithm() {
      return this.paddingAlgorithm;
   }

   public String getAlgorithmWithModeAndPadding() {
      return this.algorithm + "/" + this.mode + "/" + this.paddingAlgorithm;
   }

   public EncryptedValueRule getEncryptedValueRule() {
      return this.encryptedValueRule;
   }

   @Override
   public String toString() {
      return "EncryptionProtectionRule :: Name : \""
         + this.name
         + "\" Provider : \""
         + this.encryptionProvider
         + "\" Scope : \""
         + this.scope
         + "\" Algorithm : \""
         + this.algorithm
         + "\" Size : \""
         + this.size
         + "\"";
   }

   public static enum Scope {
      common,
      org;
   }
}
