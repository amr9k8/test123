package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SerializationUtil {
   public static ByteArrayOutputStream serialize(HashMap<String, Object> map) {
      try {
         String implClass = CommonUtil.getProductParamValue(
            "CLUSTER_SERIALIZATION_IMPL", "com.manageengine.ads.fw.onpremise.loadbalancing.clustering.DefaultSerializationImpl"
         );
         SerializationInterface serializationInstance = (SerializationInterface)new WhitelistedReflectionHandler()
            .forName(implClass, "", SerializationInterface.class.getName())
            .newInstance();
         return serializationInstance.serialize(map);
      } catch (Exception var3) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "Error in SerializationUtil.serialize", (Throwable)var3);
         return null;
      }
   }

   public static Map<String, Object> deserailize(byte[] bytes) {
      try {
         String implClass = CommonUtil.getProductParamValue(
            "CLUSTER_SERIALIZATION_IMPL", "com.manageengine.ads.fw.onpremise.loadbalancing.clustering.DefaultSerializationImpl"
         );
         SerializationInterface serializationInstance = (SerializationInterface)new WhitelistedReflectionHandler()
            .forName(implClass, "", SerializationInterface.class.getName())
            .newInstance();
         return serializationInstance.deserailize(bytes);
      } catch (Exception var3) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "Error in SerializationUtil.deserailize", (Throwable)var3);
         return null;
      }
   }
}
