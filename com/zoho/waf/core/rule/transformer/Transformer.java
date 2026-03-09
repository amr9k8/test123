package com.zoho.waf.core.rule.transformer;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Logger;

public abstract class Transformer {
   public static final String TRANSFORMERTYPE = "TRANSFORMER_TYPE";
   private static final String TRANSFORMER_ID = "TRANSFORMER_AUTO_ID";
   private static final String NAME = "NAME";
   private static final Logger LOGGER = Logger.getLogger(SplitTransformer.class.getName());
   private long transformer_id;
   private String name;

   public Transformer(DataFormat ro) {
      this.transformer_id = WAFCommonUtil.toLong(ro.get("TRANSFORMER_AUTO_ID"));
      this.name = ro.getString("NAME");
   }

   public String getName() {
      return this.name;
   }

   public abstract Transformer.TRANSFORMER_TYPE getTransformerType();

   public abstract Object transform(Object var1);

   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = formatter.newInstance();
      if (this.transformer_id != -1L) {
         ro.put("TRANSFORMER_AUTO_ID", this.transformer_id);
      }

      if (this.name != null) {
         ro.put("NAME", this.name);
      }

      ro.put("TRANSFORMER_TYPE", this.getTransformerType().name());
      return ro;
   }

   public static enum TRANSFORMER_TYPE {
      SPLIT;

      // $VF: synthetic method
      private static Transformer.TRANSFORMER_TYPE[] $values() {
         return new Transformer.TRANSFORMER_TYPE[]{SPLIT};
      }
   }
}
