package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.esotericsoftware.kryo.Kryo;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

public interface SerializationInterface {
   ByteArrayOutputStream serialize(HashMap<String, Object> var1);

   Map<String, Object> deserailize(byte[] var1);

   void registerClases(Kryo var1);
}
