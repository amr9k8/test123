package com.zoho.waf.util.xml;

import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.xerces.util.SecurityManager;

public class DOMParserAPI {
   private static final Logger LOGGER = Logger.getLogger(DOMParserAPI.class.getName());

   public static DocumentBuilder getDocumentBuilder() {
      return getDocumentBuilder(false, false);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion) {
      return getDocumentBuilder(allowInlineEntityExpansion, false);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity) {
      Properties dbfFeatures = null;
      if (!allowExternalEntity) {
         dbfFeatures = new Properties();
         dbfFeatures.put("http://xml.org/sax/features/external-general-entities", false);
         dbfFeatures.put("http://xml.org/sax/features/external-parameter-entities", false);
      }

      return getDocumentBuilder(allowInlineEntityExpansion, allowExternalEntity, dbfFeatures);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity, Properties dbfFeatures) {
      DocumentBuilder docBuilder = null;

      try {
         if (docBuilder == null) {
            docBuilder = createDocumentBuilder(allowInlineEntityExpansion, allowExternalEntity, dbfFeatures);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Unable to initialize document builder", (Throwable)var5);
      }

      return docBuilder;
   }

   public static DocumentBuilder createDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity, Properties dbfFeatures) {
      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         int inlineEntityExpansionCount = 0;
         if (allowInlineEntityExpansion) {
            inlineEntityExpansionCount = 1000;
         }

         SecurityManager manager = new SecurityManager();
         manager.setEntityExpansionLimit(inlineEntityExpansionCount);
         factory.setAttribute("http://apache.org/xml/properties/security-manager", manager);
         if (dbfFeatures != null) {
            for (Object featureName : dbfFeatures.keySet()) {
               String name = featureName.toString();
               String val = dbfFeatures.get(name).toString();
               boolean value = Boolean.parseBoolean(val);
               factory.setFeature(name, value);
            }
         }

         DocumentBuilder builder = factory.newDocumentBuilder();
         if (!allowExternalEntity) {
            builder.setEntityResolver(new DummyEntityResolver());
         }

         return builder;
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, null, var11);
         return null;
      }
   }
}
