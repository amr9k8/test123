package com.adventnet.iam.security;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;

public class ParamInfo<T> {
   private String name;
   private ParameterRule rule;
   private List<String> valueList = new ArrayList<>();
   private List<String> decryptedValueList;
   private List<T> objectList = new ArrayList<>();
   private List<T> decryptedObjectList;
   private List<String> source = new ArrayList<>();
   private Map<String, Object> infoMap;

   public ParamInfo(String paramName, T valueObj, T decryptedValueObj, ParameterRule parameterRule, String source) {
      this.name = paramName;
      this.rule = parameterRule;
      this.valueList.add(valueObj.toString());
      this.objectList.add(valueObj);
      if (decryptedValueObj != null) {
         if (this.decryptedValueList == null) {
            this.decryptedValueList = new ArrayList<>();
            this.decryptedObjectList = new ArrayList<>();
         }

         this.decryptedValueList.add(decryptedValueObj.toString());
         this.decryptedObjectList.add(decryptedValueObj);
      }

      this.source.add(source);
   }

   public void addParam(T valueObj, T decryptedValueObj, String source) {
      this.valueList.add(valueObj.toString());
      this.objectList.add(valueObj);
      if (decryptedValueObj != null) {
         this.decryptedValueList.add(decryptedValueObj.toString());
         this.decryptedObjectList.add(decryptedValueObj);
      }

      this.source.add(source);
   }

   void updateValueList(String value, String decryptedValue) {
      int lastIndex = this.valueList.size() - 1;
      this.valueList.set(lastIndex, value);
      if (decryptedValue != null && this.decryptedValueList != null) {
         int decryptedLastIndex = this.decryptedValueList.size() - 1;
         this.decryptedValueList.set(decryptedLastIndex, decryptedValue);
      }
   }

   List<String> getValueList() {
      return this.valueList;
   }

   String getDecryptedValue() {
      return this.decryptedValueList != null ? this.decryptedValueList.get(0) : null;
   }

   List<T> getObjectList() {
      return this.objectList;
   }

   String getValue() {
      return this.valueList.get(0);
   }

   Object getObject() {
      return this.objectList.get(0);
   }

   Object getDecryptedObject() {
      return this.decryptedObjectList != null ? this.decryptedObjectList.get(0) : null;
   }

   public String[] getValueListToArray() {
      return this.valueList.toArray(new String[0]);
   }

   public Map<String, Object> toMap() {
      if (this.name.equals("zoho-inputstream")) {
         return null;
      } else {
         if (this.infoMap == null) {
            this.infoMap = new HashMap<>();
            this.infoMap.put("_c_name", this.name);
            if (this.rule.isSecret()) {
               this.infoMap.put("secret", this.rule.isSecret());
            }

            HttpServletRequest request = SecurityUtil.getCurrentRequest();
            if (request != null && SecurityFilterProperties.getInstance(request).isDevelopmentMode()) {
               this.infoMap.put("value", this.valueList);
            }

            this.infoMap.put("source", this.source);
            if (this.rule.isExtraParamRule()) {
               this.infoMap.put("isEP", true);
            }

            this.infoMap.toString();
         }

         return this.infoMap;
      }
   }

   boolean isSecret() {
      return this.rule.isSecret();
   }

   List<String> getSource() {
      return this.source;
   }

   String getName() {
      return this.name;
   }
}
