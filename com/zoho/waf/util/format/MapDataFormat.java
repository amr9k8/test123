package com.zoho.waf.util.format;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class MapDataFormat implements DataFormat<Map> {
   private final Map<String, Object> object;

   public MapDataFormat(Map<String, Object> object) {
      this.object = object;
   }

   @Override
   public Iterator<String> keys() {
      return this.object.keySet().iterator();
   }

   @Override
   public void put(String key, Object value) {
      if (value != null) {
         this.object.put(key, value);
      }
   }

   @Override
   public Object get(String key) {
      return this.object.get(key);
   }

   @Override
   public String getString(String key) {
      Object value = this.get(key);
      return value instanceof String ? (String)value : null;
   }

   @Override
   public boolean isChild(Object value) {
      return value instanceof Map;
   }

   @Override
   public boolean isChildIterator(Object value) {
      return value instanceof List;
   }

   @Override
   public void putChild(String key, Object value) {
      this.object.put(key, value);
   }

   @Override
   public Object getFirstChild(String key) {
      return this.object.get(key);
   }

   @Override
   public Collection<DataFormat> getAllChildAsFormat(String key) {
      Object value = this.object.get(key);
      if (value != null && value instanceof List) {
         List<Map<String, Object>> valueArray = (List<Map<String, Object>>)value;
         Collection<DataFormat> representationObjects = new ArrayList<>();

         for (int i = 0; i < valueArray.size(); i++) {
            representationObjects.add(new MapDataFormat(valueArray.get(i)));
         }

         return representationObjects;
      } else {
         return null;
      }
   }

   @Override
   public DataFormatIterator getAllChildFormatIterator(String key) {
      if (this.object.get(key) instanceof List) {
         List childDataFormat = (List)this.object.get(key);
         return new MapDataFormatIterator(childDataFormat.iterator());
      } else {
         return null;
      }
   }

   @Override
   public DataFormat getFirstChildAsFormat(String key) {
      Object obj = this.object.get(key);
      return obj != null && obj instanceof Map ? new MapDataFormat((Map<String, Object>)obj) : null;
   }

   @Override
   public void putChildViaFormat(String key, DataFormat value) {
      this.put(key, value.getOriginal());
   }

   @Override
   public void putChildViaFormat(String key, Collection<DataFormat> values) {
      List<Map<String, Object>> array = new ArrayList<>();

      for (DataFormat representationObject : values) {
         array.add((Map<String, Object>)representationObject.getOriginal());
      }

      this.put(key, array);
   }

   @Override
   public DataFormat getChildFormat(String key) {
      Object obj = this.object.get(key);
      return obj != null && obj instanceof Map ? new MapDataFormat((Map<String, Object>)obj) : null;
   }

   public Map<String, Object> getOriginal() {
      return this.object;
   }

   @Override
   public FormatFactory getFormatterFactory() {
      return FormatFactory.MAP;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getOriginal() {
      return this.getOriginal();
   }
}
