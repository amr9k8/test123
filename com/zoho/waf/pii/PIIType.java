package com.zoho.waf.pii;

import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class PIIType {
   private static final String SENSITIVITY_LEVEL = "SENSITIVITY_LEVEL";
   private String piiTypeName;
   private PIIConstants.Sensitivity sensitivityLevel;
   private PIIConstants.Category category;

   public PIIType(DataFormat data, PIIConstants.Category category) {
      this.category = category;
      this.piiTypeName = data.getString("NAME");
      this.sensitivityLevel = PIIConstants.Sensitivity.valueOf(StringUtil.toUpperCase(data.getString("SENSITIVITY_LEVEL")));
   }

   public String getPIITypeName() {
      return this.piiTypeName;
   }

   public PIIConstants.Sensitivity getSensitivityLevel() {
      return this.sensitivityLevel;
   }

   public PIIConstants.Category getCategory() {
      return this.category;
   }

   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      if (this.piiTypeName != null) {
         data.put("NAME", this.piiTypeName);
      }

      if (this.sensitivityLevel != null) {
         data.put("SENSITIVITY_LEVEL", this.sensitivityLevel.name());
      }

      return data;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         PIIType other = (PIIType)obj;
         if (!this.piiTypeName.equals(other.piiTypeName)) {
            return false;
         } else {
            return this.category != other.category ? false : this.sensitivityLevel == other.sensitivityLevel;
         }
      }
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(HashCodeUtil.hashCode(this.piiTypeName), HashCodeUtil.hashCode(this.category), HashCodeUtil.hashCode(this.sensitivityLevel));
   }
}
