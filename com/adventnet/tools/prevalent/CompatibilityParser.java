package com.adventnet.tools.prevalent;

import java.io.IOException;
import java.util.HashMap;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

public class CompatibilityParser extends DefaultHandler {
   private HashMap productMap = null;
   private HashMap versionMap = null;
   private int[] productName = null;
   private int[] productVersion = null;
   private int[] showBackward = null;
   private int[] bundleNativeFiles = null;
   private int[] isTrialMacBased = null;
   private int[] allowFreeAfterExpiry = null;
   private int[] oneTimeStandardEval = null;
   private int[] isAgreementHide = null;
   private int[] mandatoryMacLicense = null;
   private Product product = null;
   private Version version = null;
   private Component comp = null;
   private boolean validate = true;

   public CompatibilityParser(String filePath) throws Exception {
      this.productMap = new HashMap();
      this.versionMap = new HashMap();
      this.parse(filePath);
   }

   BObject getObject() {
      return new BObject(
         this.productName,
         this.productVersion,
         this.showBackward,
         this.bundleNativeFiles,
         this.isTrialMacBased,
         this.allowFreeAfterExpiry,
         this.oneTimeStandardEval,
         this.versionMap,
         this.productMap,
         this.isAgreementHide,
         this.mandatoryMacLicense
      );
   }

   private void parse(String str) throws Exception {
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      factory.setXIncludeAware(false);
      SAXParser saxParser = factory.newSAXParser();
      XMLReader reader = null;
      reader = saxParser.getXMLReader();
      reader.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
      reader.setEntityResolver(new EntityResolver() {
         @Override
         public InputSource resolveEntity(String arg0, String arg1) throws SAXException, IOException {
            return null;
         }
      });
      reader.setContentHandler(this);
      reader.parse(str);
   }

   @Override
   public void startElement(String namespaceURI, String lName, String qName, Attributes at) throws SAXException {
      if (lName.equals("BackwardSupport")) {
         String pName = at.getValue(at.getIndex("ProductName"));
         this.productName = Encode.shiftBytes(pName);
         String pVersion = at.getValue(at.getIndex("ProductVersion"));
         this.productVersion = Encode.shiftBytes(pVersion);
         String backward = at.getValue(at.getIndex("ShowBackward"));
         if (backward != null) {
            this.showBackward = Encode.shiftBytes(backward);
         }

         String bundleNative = at.getValue(at.getIndex("BundleNativeFiles"));
         if (bundleNative != null) {
            this.bundleNativeFiles = Encode.shiftBytes(bundleNative);
         }

         String macTrial = at.getValue(at.getIndex("MacBasedTrial"));
         if (macTrial != null) {
            this.isTrialMacBased = Encode.shiftBytes(macTrial);
         }

         String allowFree = at.getValue(at.getIndex("AllowFreeAfterExpiry"));
         if (allowFree != null) {
            this.allowFreeAfterExpiry = Encode.shiftBytes(allowFree);
         }

         String oneTimeEval = at.getValue(at.getIndex("OneTimeStandardEvaluation"));
         if (oneTimeEval != null) {
            this.oneTimeStandardEval = Encode.shiftBytes(oneTimeEval);
         }

         String agreementHide = at.getValue(at.getIndex("isAgreementHide"));
         if (agreementHide != null) {
            this.isAgreementHide = Encode.shiftBytes(agreementHide);
         }

         String macbasedLicense = at.getValue(at.getIndex("mandatoryMacLicense"));
         if (macbasedLicense != null) {
            this.mandatoryMacLicense = Encode.shiftBytes(macbasedLicense);
         }
      } else if (lName.equals("OlderVersion")) {
         this.version = new Version();
         String ver = at.getValue(at.getIndex("Version"));
         this.version.setVersion(Encode.shiftBytes(ver));
         String type = at.getValue(at.getIndex("Type"));
         this.version.setType(Encode.shiftBytes(type));
         String id = at.getValue(at.getIndex("ID"));
         this.version.setID(Encode.shiftBytes(id));
         String key = ver + "_" + type;
         this.versionMap.put(key, this.version);
      } else if (lName.equals("Product")) {
         this.product = new Product();
         String id = at.getValue(at.getIndex("ID"));
         this.product.setID(Encode.shiftBytes(id));
         String type = at.getValue(at.getIndex("Type"));
         this.product.setProductLicenseType(Encode.shiftBytes(type));
         String category = at.getValue(at.getIndex("Category"));
         this.product.setProductCategory(Encode.shiftBytes(category));
         this.productMap.put(id, this.product);
      } else if (lName.equals("Component")) {
         this.comp = new Component();
         this.product.addComponent(this.comp);
         String name = at.getValue(at.getIndex("Name"));
         this.comp.setName(Encode.swap(name));
      } else if (lName.equals("Properties")) {
         String name = at.getValue(at.getIndex("Name"));
         String value = at.getValue(at.getIndex("Value"));
         this.comp.setProperty(name, value);
      }
   }

   private void test() {
      BObject ob = this.getObject();
      System.out.println(" getSupportedProduct :" + ob.getSupportedProduct("2.2.1", "Carrier"));
      System.out.println(" getProductName() :" + new String(Encode.revShiftBytes(ob.getProductName())));
      System.out.println(" getProductVersion() :" + new String(Encode.revShiftBytes(ob.getProductVersion())));
      System.out.println(" getBackwardState() :" + new String(Encode.revShiftBytes(ob.getBackwardState())));
      System.out.println(" getNativeFilesState() :" + new String(Encode.revShiftBytes(ob.getNativeFilesState())));
   }

   public static void main(String[] ar) throws Exception {
      CompatibilityParser co = new CompatibilityParser(ar[0]);
      co.test();
   }

   class MyErrorHandler implements ErrorHandler {
      @Override
      public void error(SAXParseException exception) {
         this.printError(exception, "Parse Error Occurred ");
      }

      @Override
      public void fatalError(SAXParseException exception) {
         this.printError(exception, "Fatal error Occurred ");
      }

      @Override
      public void warning(SAXParseException exception) {
         this.printError(exception, "Warning ");
      }

      private void printError(SAXParseException ex, String message) {
         System.err.println(message + " \"" + ex.getMessage() + "\"");
         System.err.println("at line " + ex.getLineNumber() + " : column " + ex.getColumnNumber());
      }
   }
}
