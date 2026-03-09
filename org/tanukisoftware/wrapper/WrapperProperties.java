package org.tanukisoftware.wrapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

class WrapperProperties extends Properties {
   private static final long serialVersionUID = 1991422118345246456L;
   boolean m_locked = false;

   public void lock() {
      this.m_locked = true;
   }

   public void load(InputStream inStream) throws IOException {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         super.load(inStream);
      }
   }

   public Object setProperty(String key, String value) {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         return super.setProperty(key, value);
      }
   }

   public void clear() {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         super.clear();
      }
   }

   public Set entrySet() {
      return this.m_locked ? Collections.unmodifiableSet(super.entrySet()) : super.entrySet();
   }

   public Set keySet() {
      return this.m_locked ? Collections.unmodifiableSet(super.keySet()) : super.keySet();
   }

   public Object put(Object key, Object value) {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         return super.put(key, value);
      }
   }

   public void putAll(Map map) {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         super.putAll(map);
      }
   }

   public Object remove(Object key) {
      if (this.m_locked) {
         throw new IllegalStateException(WrapperManager.getRes().getString("Read Only"));
      } else {
         return super.remove(key);
      }
   }

   public Collection values() {
      return this.m_locked ? Collections.unmodifiableCollection(super.values()) : super.values();
   }
}
