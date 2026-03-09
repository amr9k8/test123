package com.zoho.waf.util.format;

import com.zoho.waf.util.error.GeneralException;
import org.json.JSONObject;

public class XML2JSON extends DataFormatConverter {
   private JSONObject object;
   protected JSONDataFormat outputFormat;

   public XML2JSON(DataFormat input) {
      this.input = input;
   }

   @Override
   protected DataFormat getNewOutputInstance() {
      if (this.outputFormat == null) {
         if (this.object == null) {
            this.object = new JSONObject();
         }

         this.outputFormat = new JSONDataFormat(this.object);
      }

      return this.outputFormat;
   }

   @Override
   protected Object getOutputFormat(String key, DataFormat inputFormat) throws GeneralException {
      XML2JSON childMap = new XML2JSON((XMLDataFormat)inputFormat);
      return childMap.getOutput().getOriginal();
   }
}
