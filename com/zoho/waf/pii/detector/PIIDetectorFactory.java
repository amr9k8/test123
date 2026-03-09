package com.zoho.waf.pii.detector;

import com.zoho.waf.pii.PIICategory;
import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.pii.detector.ml.MLDetector;
import com.zoho.waf.pii.detector.regex.PIIRegexType;
import com.zoho.waf.pii.detector.regex.RegexDetector;
import com.zoho.waf.pii.detector.zlab.ZLabPIIDetector;
import com.zoho.waf.pii.util.PIIUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.XMLDataFormat;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public class PIIDetectorFactory {
   private static final Logger LOGGER = Logger.getLogger(PIIDetectorFactory.class.getName());
   private static final String CONFIG_FILE = "PIITypeDetector.xml";
   private static final String PIITYPE_FILE = "PIITypes.xml";
   private static final String PII_TYPE = "pii-type";
   private static final String DETECTION_TYPES = "detection-types";
   private static final String REGEX_DETECTOR = "regex-detector";
   private static final Map<String, List<PIIType>> PIITYPE_LIST = new HashMap<>();
   private static final Map<String, PIIRegexType> REGEX_LIST = new HashMap<>();
   private static final Map<String, String> ZLABPII_MODEL_LIST = new HashMap<>();
   private static final Set<String> UNLOADED_PIITYPES = new HashSet<>();
   private static boolean isRegexResourceOnly;
   private static PIIDetectorFactory piiDetectorFactory;

   private PIIDetectorFactory() throws PIIException {
      loadModels(true, Arrays.asList(PIIConstants.DetectionType.COMMON, PIIConstants.DetectionType.ZLABPII, PIIConstants.DetectionType.REGEX));
   }

   private PIIDetectorFactory(String modelDir, List<PIIConstants.DetectionType> allowedDetectionTypes) throws PIIException {
      loadModels(false, allowedDetectionTypes);
   }

   public static PIIDetectorFactory createFactoryInstance() throws PIIException {
      return createFactoryInstance(null, null);
   }

   public static PIIDetectorFactory createFactoryInstance(String modelDir) throws PIIException {
      return createFactoryInstance(modelDir, PIIConstants.DetectionType.getAllDetectionTypes());
   }

   public static PIIDetectorFactory createFactoryInstance(String modelDir, List<PIIConstants.DetectionType> allowedDetectionTypes) throws PIIException {
      if (piiDetectorFactory != null) {
         LOGGER.log(Level.INFO, "Resource are already loaded");
         throw new PIIException(PIIException.PIIErrorCode.PII_DETECTOR_FACTORY_ALREADY_INITIALIZED);
      } else {
         if (modelDir == null && allowedDetectionTypes == null) {
            piiDetectorFactory = new PIIDetectorFactory();
            LOGGER.log(Level.INFO, "Resource successfully loaded from stream");
         } else {
            System.setProperty("models.dir", modelDir);
            piiDetectorFactory = new PIIDetectorFactory(modelDir, allowedDetectionTypes);
            LOGGER.log(Level.INFO, "Resource successfully loaded from specified directory {0} ", modelDir);
         }

         return piiDetectorFactory;
      }
   }

   public static PIIDetectorFactory getFactoryInstance() throws PIIException {
      if (piiDetectorFactory == null) {
         createFactoryInstance();
      }

      return piiDetectorFactory;
   }

   public PIIDetectorImpl getDetector(PIIConstants.DetectionType detectionType, PIIHandler handler) {
      switch (detectionType) {
         case REGEX:
            return new RegexDetector(handler);
         case MACHINE_LEARNING:
            if (isRegexResourceOnly()) {
               throw new RuntimeException("ML resource can't load from stream");
            }

            return new MLDetector(handler);
         case ZLABPII:
            return new ZLabPIIDetector(handler);
         default:
            return null;
      }
   }

   public PIIDetector getDetector(
      List<PIIConstants.DetectionType> detectionTypes, List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivity, PIIHandler piiHandler
   ) {
      List<PIIDetectorImpl> piiDetectors = new ArrayList<>();

      for (PIIConstants.DetectionType detectionType : detectionTypes) {
         piiDetectors.add(this.getDetector(detectionType, category, sensitivity, piiHandler));
      }

      return new CombinedPIIDetector(piiDetectors);
   }

   public PIIDetectorImpl getDetector(
      PIIConstants.DetectionType detectionType, List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivity, PIIHandler piiHandler
   ) {
      switch (detectionType) {
         case REGEX:
            return new RegexDetector(category, sensitivity, piiHandler);
         case MACHINE_LEARNING:
            if (isRegexResourceOnly()) {
               throw new RuntimeException("ML resource can't load from stream");
            }

            return new MLDetector(category, sensitivity, piiHandler);
         case ZLABPII:
            return new ZLabPIIDetector(category, sensitivity, piiHandler);
         default:
            return null;
      }
   }

   public PIIDetectorImpl getDetector(PIIConstants.DetectionType detectionType) {
      switch (detectionType) {
         case REGEX:
            return new RegexDetector();
         case MACHINE_LEARNING:
            if (isRegexResourceOnly()) {
               throw new RuntimeException("ML resource can't load from stream");
            }

            return new MLDetector();
         case ZLABPII:
            return new ZLabPIIDetector();
         default:
            return null;
      }
   }

   public PIIDetector getDetector(List<PIIConstants.DetectionType> detectionTypes) {
      List<PIIDetectorImpl> piiDetectors = new ArrayList<>();

      for (PIIConstants.DetectionType detectionType : detectionTypes) {
         piiDetectors.add(this.getDetector(detectionType));
      }

      return new CombinedPIIDetector(piiDetectors);
   }

   public PIIDetector getDetector(List<PIIConstants.DetectionType> detectionTypes, PIIHandler piiHandler) {
      List<PIIDetectorImpl> piiDetectors = new ArrayList<>();

      for (PIIConstants.DetectionType detectionType : detectionTypes) {
         piiDetectors.add(this.getDetector(detectionType, piiHandler));
      }

      return new CombinedPIIDetector(piiDetectors);
   }

   public static Map<String, PIIRegexType> getPiiRegexList() {
      return REGEX_LIST;
   }

   public static Map<String, List<PIIType>> getPiiInfoList() {
      return PIITYPE_LIST;
   }

   public static Map<String, String> getModelsList() {
      return ZLABPII_MODEL_LIST;
   }

   public static boolean isRegexResourceOnly() {
      return isRegexResourceOnly;
   }

   public static Set<String> getUnloadedPIITypes() {
      return UNLOADED_PIITYPES;
   }

   private static void loadModels(boolean loadFromStream, List<PIIConstants.DetectionType> allowedDetectionTypes) throws PIIException {
      isRegexResourceOnly = loadFromStream;

      try {
         if (allowedDetectionTypes.contains(PIIConstants.DetectionType.ZLABPII)) {
            for (Entry<String, String> model : ZLABPII_MODEL_LIST.entrySet()) {
               if (canLoadModel(loadFromStream, getDictionaryModelPath(model.getKey()))) {
                  Class<?> piiClass = Class.forName(getModelClass(model.getKey()));
                  piiClass.getMethod("getInstance", boolean.class).invoke(null, loadFromStream);
               } else {
                  if (model.getValue() == null) {
                     LOGGER.log(Level.SEVERE, "context dictionaries and en-tokenizer-custom.bin are needed for ZLABPII Detection");
                     throw new PIIException(PIIException.PIIErrorCode.PII_DETECTOR_FACTORY_INITIALIZATION_FAILED);
                  }

                  UNLOADED_PIITYPES.add(model.getValue());
               }
            }
         }

         if (allowedDetectionTypes.contains(PIIConstants.DetectionType.MACHINE_LEARNING) && canLoadModel(loadFromStream, "mlModels")) {
            Class<?> piiClass = Class.forName("com.zoho.waf.pii.detector.ml.NameFinderMLModel");
            piiClass.getMethod("getInstance", boolean.class).invoke(null, loadFromStream);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at loading ML models: {0}", var5.getMessage());
         throw new PIIException(PIIException.PIIErrorCode.PII_DETECTOR_FACTORY_INITIALIZATION_FAILED, var5);
      }

      initPiiDetectorResources(
         PIIUtil.class.getClassLoader().getResourceAsStream("PIITypes.xml"),
         PIIUtil.class.getClassLoader().getResourceAsStream("PIITypeDetector.xml"),
         allowedDetectionTypes
      );
   }

   private static boolean canLoadModel(boolean loadFromStream, String path) {
      return loadFromStream
         ? PIIUtil.class.getClassLoader().getResource("nerfinder/" + path) != null
         : new File(System.getProperty("model.dir") + path).exists();
   }

   private static void initPiiDetectorResources(InputStream piiTypeInfo, InputStream piiDetectorInfo, List<PIIConstants.DetectionType> allowedDetectionType) throws PIIException {
      try {
         PIITYPE_LIST.clear();
         REGEX_LIST.clear();
         Document piiDetectorDoc = XMLUtil.parse(piiDetectorInfo);
         Collection<Element> piiDetectorElements = XMLUtil.getChildElementsByTagName(piiDetectorDoc.getDocumentElement(), "pii-type-detector");
         Map<String, List<String>> piiDetectionTypes = new HashMap<>();

         for (Element piiDetectorElement : piiDetectorElements) {
            DataFormat piiDetectorData = new XMLDataFormat(piiDetectorElement);
            String piiName = piiDetectorData.getString("pii-type");
            piiDetectionTypes.put(piiName, StringUtil.splitToList(",", piiDetectorData.getString("detection-types")));
            DataFormat regexDetectorData;
            if ((regexDetectorData = piiDetectorData.getFirstChildAsFormat("regex-detector")) != null) {
               REGEX_LIST.put(piiName, new PIIRegexType(regexDetectorData));
            }
         }

         Document piiTypeDoc = XMLUtil.parse(piiTypeInfo);

         for (Element piiCategoryElement : XMLUtil.getChildElementsByTagName(piiTypeDoc.getDocumentElement(), "PIICategory")) {
            PIICategory piiCategory = new PIICategory(new XMLDataFormat(piiCategoryElement));

            for (Entry<String, PIIType> piiType : piiCategory.getPIITypes().entrySet()) {
               if (!UNLOADED_PIITYPES.contains(piiType.getKey())) {
                  for (String detectionType : piiDetectionTypes.get(piiType.getKey())) {
                     String uniqueKeyString = PIIUtil.createUniqueKeyFromStrings(
                        piiCategory.getPIICategory().name(), piiType.getValue().getSensitivityLevel().name(), detectionType.toUpperCase()
                     );
                     if (PIITYPE_LIST.get(uniqueKeyString) == null) {
                        PIITYPE_LIST.put(uniqueKeyString, new ArrayList<>());
                     }

                     PIITYPE_LIST.get(uniqueKeyString).add(piiType.getValue());
                  }
               }
            }
         }
      } catch (IOException | SAXException var16) {
         LOGGER.log(Level.WARNING, var16.getMessage());
         throw new PIIException(PIIException.PIIErrorCode.PII_DETECTOR_FACTORY_INITIALIZATION_FAILED, var16);
      }
   }

   private static String getModelClass(String model) {
      return model.substring(0, model.indexOf(58));
   }

   private static String getDictionaryModelPath(String model) {
      return model.substring(model.indexOf(58) + 1);
   }

   static {
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZCityModel:city.bin", "City");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZContextModel:context/", null);
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZCountryCodeModel:countrycode.bin", "CountryCode");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZCountryModel:country.bin", "Country");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZDegreeModel:degree.bin", "Degree");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZEthnicityModel:ethnicity.bin", "Ethnicity");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZISOModel:iso.bin", "ISO");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZOccupationModel:occupation.bin", "Occupation");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZOrgModel:org.bin", "Org");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZPersonModel:person.bin", "PersonName");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZPincodeModel:pincode.bin", "Pincode");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZPlaceModel:places.bin", "Place");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZRegionModel:region.bin", "Region");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZStateModel:state.bin", "State");
      ZLABPII_MODEL_LIST.put("com.zlabs.pii.models.ZTokenizerModel:en-tokenizer-custom.bin", null);
   }
}
