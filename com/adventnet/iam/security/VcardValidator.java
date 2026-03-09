package com.adventnet.iam.security;

import com.adventnet.iam.parser.Parser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class VcardValidator extends DataFormatValidator {
   private static final Logger LOGGER = Logger.getLogger(VcardValidator.class.getName());
   private Map<String, List<String>> requestVcardMap = null;
   private Map<String, List<String>> resultVcardMap = null;

   List<Map<String, List<String>>> parseAndValidateVcardFormat(String paramName, String parameterValue, TemplateRule templateRule, ParameterRule paramRule) {
      String lineDelimeter = "\n";
      String keyValueDelimeter = ":";
      int splitLimit = 2;
      List<VcardProperty> vcardPropertyList = Parser.parseVcard(parameterValue, lineDelimeter, keyValueDelimeter, 2);
      return this.validateVcardArray(paramName, vcardPropertyList, templateRule, paramRule);
   }

   List<Map<String, List<String>>> validateVcardArray(String paramName, List<VcardProperty> vcardArrayList, TemplateRule templateRule, ParameterRule paramRule) {
      List<VcardProperty> vcardObjectList = new LinkedList<>();
      List<Map<String, List<String>>> validVcardArrayList = new LinkedList<>();
      boolean validVcardContent = false;
      int noOfVCards = 0;

      for (VcardProperty vcardArrayProperty : vcardArrayList) {
         vcardObjectList.add(vcardArrayProperty);
         if ("BEGIN".equals(vcardArrayProperty.getKey())) {
            if (validVcardContent) {
               vcardObjectList.clear();
               LOGGER.log(Level.SEVERE, " Valid Vcard Array must End with the END:VCARD before starting another vcard(BEGIN:VCARD) \n");
               throw new IAMSecurityException("VCARD/VCARDARRAY PARSE ERROR");
            }

            validVcardContent = true;
         } else {
            if (!validVcardContent) {
               LOGGER.log(
                  Level.SEVERE,
                  " extra Key-value pairs {0}:{1}  must be within BEGIN:VCARD and END:VCARD properties \n",
                  new Object[]{vcardArrayProperty.getKey(), vcardArrayProperty.getValue()}
               );
               throw new IAMSecurityException("VCARD/VCARDARRAY PARSE ERROR");
            }

            if ("END".equals(vcardArrayProperty.getKey()) && validVcardContent) {
               if (++noOfVCards > paramRule.getArraysizeInRange().getUpperLimit()) {
                  LOGGER.log(Level.SEVERE, "Number of vcards present in the parameter \"{0}\" are more than the configured size", paramName);
                  throw new IAMSecurityException("ARRAY_SIZE_OUT_OF_RANGE");
               }

               this.requestVcardMap = new LinkedHashMap<>();
               this.resultVcardMap = new LinkedHashMap<>();
               this.requestVcardMap = this.convertListToMap(vcardObjectList);
               this.resultVcardMap = this.validateVcardObject(paramName, templateRule);
               validVcardArrayList.add(this.resultVcardMap);
               validVcardContent = false;
               vcardObjectList.clear();
            }
         }
      }

      if (validVcardArrayList.size() <= 0) {
         LOGGER.log(Level.SEVERE, " Valid Vcard Object/Array must start with BEGIN:VCARD and End with the END:VCARD \n");
         throw new IAMSecurityException("VCARD/VCARDARRAY PARSE ERROR");
      } else if (paramRule.getArraysizeInRange().getLowerLimit() > noOfVCards) {
         LOGGER.log(Level.SEVERE, "Number of vcards present in the parameter \"{0}\" are less than the configured size", paramName);
         throw new IAMSecurityException("ARRAY_SIZE_OUT_OF_RANGE");
      } else {
         return validVcardArrayList;
      }
   }

   Map<String, List<String>> validateVcardObject(String paramName, TemplateRule templateRule) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      templateRule.validateDataFormat(request, this);
      return this.reArrangeVcardMap();
   }

   private Map<String, List<String>> reArrangeVcardMap() {
      Map<String, List<String>> reArrangedVcardMap = new LinkedHashMap<>();

      for (String vcardKey : this.requestVcardMap.keySet()) {
         if (this.resultVcardMap.containsKey(vcardKey)) {
            reArrangedVcardMap.put(vcardKey, this.resultVcardMap.get(vcardKey));
         }
      }

      return reArrangedVcardMap;
   }

   Map<String, List<String>> convertListToMap(List<VcardProperty> vcardObjectPropertyList) {
      Map<String, List<String>> vcardMap = new LinkedHashMap<>();

      for (VcardProperty vcardProperty : vcardObjectPropertyList) {
         if (!vcardMap.containsKey(vcardProperty.getKey())) {
            List<String> values = new LinkedList<>();
            values.add(vcardProperty.getValue());
            vcardMap.put(vcardProperty.getKey(), values);
         } else if (!vcardMap.get(vcardProperty.getKey()).contains(vcardProperty.getValue())) {
            vcardMap.get(vcardProperty.getKey()).add(vcardProperty.getValue());
         }
      }

      return vcardMap;
   }

   private String formatVcardProperty(String vcardKey, List<String> vcardValuesAsList) {
      StringBuilder returnValue = new StringBuilder();

      for (String values : vcardValuesAsList) {
         returnValue.append(vcardKey + ":" + values + "\n");
      }

      return returnValue.toString();
   }

   public String getVcardFormatAsString(List<Map<String, List<String>>> validVcardArray) {
      StringBuilder sb = new StringBuilder();

      for (Map<String, List<String>> vcardObjectMap : validVcardArray) {
         for (String vcardObjectKey : vcardObjectMap.keySet()) {
            sb.append(this.formatVcardProperty(vcardObjectKey, vcardObjectMap.get(vcardObjectKey)));
         }
      }

      return sb.toString();
   }

   @Override
   List<String> getKeySet() {
      return new ArrayList<>(this.requestVcardMap.keySet());
   }

   @Override
   List<String> getList(String key) {
      return this.requestVcardMap.get(key);
   }

   @Override
   void setList(String key, List<String> value) {
      this.resultVcardMap.put(key, value);
   }

   @Override
   boolean hasValidated(String key) {
      return this.resultVcardMap.containsKey(key);
   }

   @Override
   ZSecConstants.DataType getDataFormatType() {
      return ZSecConstants.DataType.Vcard;
   }
}
