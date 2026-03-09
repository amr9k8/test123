package com.zoho.waf.util.format;

import com.zoho.waf.util.error.GeneralException;
import java.util.HashMap;
import org.json.JSONObject;

public class JSON2Map extends DataFormatConverter {
   public JSON2Map(JSONDataFormat dataFormat) {
      super(dataFormat);
   }

   @Override
   protected DataFormat getNewOutputInstance() {
      return new MapDataFormat(new HashMap<>());
   }

   @Override
   protected Object getOutputFormat(String key, DataFormat inputFormat) throws GeneralException {
      JSON2Map childMap = new JSON2Map((JSONDataFormat)inputFormat);
      return childMap.getOutput().getOriginal();
   }

   public static void main(String[] args) throws Exception {
      JSONObject object = new JSONObject();
      object.put("Shan", "Shan1");
      object.put("Nathan", "Nathan1");
      object.put("Nalin", "Nalin1");
      object.put("Aadhi", "Aadhi1");
      JSONObject object1 = new JSONObject();
      object1.put("Anand", "Anand1");
      object1.put("Sandeep", "Sandeep1");
      object1.put("Giri", "Giri1");
      object1.put("Ruban", "Ruban1");
      object.put("child", object1);
      JSONDataFormat input = new JSONDataFormat(object);
      JSON2Map map = new JSON2Map(input);
      MapDataFormat output = (MapDataFormat)map.getOutput();
   }
}
