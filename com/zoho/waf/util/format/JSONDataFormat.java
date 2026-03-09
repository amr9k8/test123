package com.zoho.waf.util.format;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONDataFormat implements DataFormat<JSONObject> {
   private final JSONObject object;

   public JSONDataFormat(JSONObject object) {
      this.object = object;
   }

   @Override
   public Iterator<String> keys() {
      return this.object.keys();
   }

   @Override
   public void put(String key, Object value) {
      this.object.put(key, value);
   }

   @Override
   public Object get(String key) {
      return this.object.opt(key);
   }

   @Override
   public String getString(String key) {
      Object value = this.get(key);
      return value instanceof String ? (String)value : null;
   }

   @Override
   public boolean isChild(Object value) {
      return value instanceof JSONObject;
   }

   @Override
   public boolean isChildIterator(Object value) {
      return value instanceof JSONArray;
   }

   @Override
   public void putChild(String key, Object value) {
      JSONArray array = this.object.optJSONArray(key);
      if (array == null) {
         array = new JSONArray();
         this.object.put(key, array);
      }

      array.put(value);
   }

   @Override
   public Object getFirstChild(String key) {
      return this.object.optJSONObject(key);
   }

   @Override
   public Collection<DataFormat> getAllChildAsFormat(String componentKey) {
      JSONArray componentArray = this.object.optJSONArray(componentKey);
      if (componentArray == null) {
         return null;
      } else {
         Collection<DataFormat> representationObjects = new ArrayList<>();

         for (int i = 0; i < componentArray.length(); i++) {
            representationObjects.add(new JSONDataFormat(componentArray.getJSONObject(i)));
         }

         return representationObjects;
      }
   }

   @Override
   public DataFormatIterator getAllChildFormatIterator(String key) {
      JSONArray componentArray = this.object.optJSONArray(key);
      return componentArray != null ? new JSONDataFormatIterator(componentArray.iterator()) : null;
   }

   @Override
   public DataFormat getFirstChildAsFormat(String key) {
      JSONObject componentObject = this.object.optJSONObject(key);
      return componentObject != null ? new JSONDataFormat(componentObject) : null;
   }

   @Override
   public void putChildViaFormat(String key, DataFormat value) {
      this.put(key, value.getOriginal());
   }

   @Override
   public void putChildViaFormat(String key, Collection<DataFormat> values) {
      JSONArray array = new JSONArray();

      for (DataFormat representationObject : values) {
         array.put(representationObject.getOriginal());
      }

      this.put(key, array);
   }

   @Override
   public void putChildViaFormatIterator(String key, DataFormatIterator valuesIterator) {
      JSONArray array = new JSONArray();

      while (valuesIterator.hasNext()) {
         array.put(valuesIterator.next().getOriginal());
      }

      this.put(key, array);
   }

   @Override
   public DataFormat getChildFormat(String key) {
      return new JSONDataFormat(this.object.optJSONObject(key));
   }

   public JSONObject getOriginal() {
      return this.object;
   }

   @Override
   public FormatFactory getFormatterFactory() {
      return FormatFactory.JSON;
   }

   @Override
   public DataFormat convertTo(FormatFactory formatFactory) {
      DataFormat dataFormat = formatFactory.newInstance();
      Iterator<String> keys = this.object.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         if (this.object.get(key) instanceof JSONObject) {
            JSONDataFormat childobject = (JSONDataFormat)this.getFirstChildAsFormat(key);
            dataFormat.put(key, childobject.getOriginal().toMap());
         } else if (!(this.object.get(key) instanceof JSONArray)) {
            dataFormat.put(key, this.object.get(key));
         } else {
            Collection<Map> mapDatas = new ArrayList<>();

            for (DataFormat childobject : this.getAllChildAsFormat(key)) {
               mapDatas.add(((JSONDataFormat)childobject).getOriginal().toMap());
            }

            dataFormat.put(key, mapDatas);
         }
      }

      return dataFormat;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getOriginal() {
      return this.getOriginal();
   }
}
