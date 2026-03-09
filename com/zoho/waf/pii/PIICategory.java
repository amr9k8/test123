package com.zoho.waf.pii;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public class PIICategory {
   static final String NAME = "NAME";
   private static final String PIITYPE = "PIITYPE";
   private PIIConstants.Category piiCategory;
   private Map<String, PIIType> piiTypes;

   public PIICategory(DataFormat data) throws PIIException {
      this.piiCategory = PIIConstants.Category.valueOf(data.getString("NAME").toUpperCase());
      this.initPIITypes(data.getAllChildAsFormat("PIITYPE"));
   }

   private void initPIITypes(Collection<DataFormat> piiTypesDatas) throws PIIException {
      if (piiTypesDatas != null) {
         this.piiTypes = new HashMap<>();

         for (DataFormat data : piiTypesDatas) {
            PIIType piiType = new PIIType(data, this.piiCategory);
            if (this.piiTypes.containsKey(piiType.getPIITypeName())) {
               throw new PIIException(PIIException.PIIErrorCode.DUPLICATE_PII_TYPE);
            }

            this.piiTypes.put(piiType.getPIITypeName(), piiType);
         }
      }
   }

   public Map<String, PIIType> getPIITypes() {
      return this.piiTypes;
   }

   public PIIConstants.Category getPIICategory() {
      return this.piiCategory;
   }

   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      if (this.piiCategory != null) {
         data.put("NAME", this.piiCategory.name());
      }

      if (this.piiTypes != null) {
         Collection<DataFormat> piiTypesData = new ArrayList<>();

         for (PIIType piiType : this.piiTypes.values()) {
            piiTypesData.add(piiType.getData(format));
         }

         data.putChildViaFormat("PIITYPE", piiTypesData);
      }

      return data;
   }
}
