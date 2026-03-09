package com.zoho.waf.core.rule.transformer;

import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class SplitTransformer extends Transformer {
   private static final String DELIMITER = "DELIMITER";
   private String delimiter;

   public SplitTransformer(DataFormat object) {
      super(object);
      this.delimiter = object.getString("DELIMITER");
   }

   @Override
   public Object transform(Object object) {
      return object instanceof String ? StringUtil.splitToList(this.delimiter, (String)object) : null;
   }

   @Override
   public Transformer.TRANSFORMER_TYPE getTransformerType() {
      return Transformer.TRANSFORMER_TYPE.SPLIT;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.delimiter != null) {
         ro.put("DELIMITER", this.delimiter);
      }

      return ro;
   }
}
