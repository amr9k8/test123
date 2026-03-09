package com.adventnet.taskengine.internal;

import java.util.HashMap;
import java.util.Iterator;
import java.util.TreeMap;

public class QuickSortedMap {
   private TreeMap keyMap = new TreeMap();
   private HashMap valueMap = new HashMap();

   public boolean isEmpty() {
      return !this.keyMap.keySet().iterator().hasNext();
   }

   public boolean containsValue(Object value) {
      return this.valueMap.containsKey(value);
   }

   public boolean containsKey(Object key) {
      return this.keyMap.containsKey(key);
   }

   public void put(Object key, Object taskInputID) {
      this.keyMap.put(key, taskInputID);
      this.valueMap.put(taskInputID, key);
   }

   public Object firstKey() {
      return this.keyMap.firstKey();
   }

   public Iterator<Long> keySet() {
      return new TreeMap(this.keyMap).keySet().iterator();
   }

   public Object getValue(Object key) {
      return this.keyMap.get(key);
   }

   public Object remove(Object key) {
      Object value = this.keyMap.remove(key);
      this.valueMap.remove(value);
      return value;
   }

   public Object removeValue(Object value) {
      Object key = this.valueMap.remove(value);
      if (key != null) {
         this.keyMap.remove(key);
      }

      return key;
   }

   public int size() {
      return this.keyMap.size();
   }

   @Override
   public String toString() {
      return this.keyMap.toString();
   }
}
