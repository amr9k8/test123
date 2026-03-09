package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.ReferenceFormat;

public interface NumericDefinition extends StringDefinition {
   public static enum NUMERIC_REFERENCE_FORMAT implements ReferenceFormat {
      RANGE;

      @Override
      public String getFormat() {
         return this.name();
      }

      // $VF: synthetic method
      private static NumericDefinition.NUMERIC_REFERENCE_FORMAT[] $values() {
         return new NumericDefinition.NUMERIC_REFERENCE_FORMAT[]{RANGE};
      }
   }
}
