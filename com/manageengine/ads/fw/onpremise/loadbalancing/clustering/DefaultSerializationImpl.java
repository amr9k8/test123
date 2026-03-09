package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.Kryo.DefaultInstantiatorStrategy;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.objenesis.strategy.StdInstantiatorStrategy;

public class DefaultSerializationImpl implements SerializationInterface {
   @Override
   public ByteArrayOutputStream serialize(HashMap<String, Object> map) {
      Kryo kryo = new Kryo();
      this.registerClases(kryo);
      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      Output output = new Output(baos);
      kryo.writeObject(output, map);
      output.close();
      return baos;
   }

   @Override
   public Map<String, Object> deserailize(byte[] bytes) {
      Kryo kryo = new Kryo();
      this.registerClases(kryo);
      kryo.setInstantiatorStrategy(new DefaultInstantiatorStrategy(new StdInstantiatorStrategy()));
      ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
      Input input = new Input(bais);
      HashMap<String, Object> map = (HashMap<String, Object>)kryo.readObject(input, HashMap.class);
      input.close();
      return map;
   }

   @Override
   public void registerClases(Kryo kryo) {
      kryo.setRegistrationRequired(true);
      kryo.register(HashMap.class);
      kryo.register(TreeMap.class);
      kryo.register(JSONObject.class);
      kryo.register(JSONArray.class);
      kryo.register(ArrayList.class);
      kryo.register(ConcurrentHashMap.class);
      kryo.register(Hashtable.class);
      kryo.register(AlterTableQuery.class);
      kryo.register(Properties.class);
      kryo.register(TableDefinition.class);
      kryo.register(byte[].class);
   }
}
