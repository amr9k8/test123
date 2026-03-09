package com.zoho.waf.util.stats;

import com.zoho.waf.util.ConverterUtil;
import com.zoho.waf.util.wrapper.KeyBase;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class StatsKeyBase extends KeyBase {
   public final long startTimestamp;

   public StatsKeyBase() {
      this(System.currentTimeMillis());
   }

   public StatsKeyBase(long timestamp) {
      this.startTimestamp = timestamp - timestamp % this.getMeasurement().getWindowDuration().toMillis();
   }

   public abstract Measurement getMeasurement();

   public JSONObject toJson() throws JSONException, IllegalArgumentException, IllegalAccessException {
      JSONObject json = new JSONObject();

      for (Class<? extends KeyBase> clazz = (Class<? extends KeyBase>)this.getClass(); clazz != null; clazz = (Class<? extends KeyBase>)clazz.getSuperclass()) {
         for (Field field : clazz.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && Modifier.isPublic(field.getModifiers())) {
               json.put((String)ConverterUtil.LOWER_CAMEL_TO_LOWER_UNDERSCORE.convert(field.getName()), field.get(this));
            }
         }

         if (KeyBase.class.getName().equals(clazz.getSuperclass().getName())) {
            break;
         }
      }

      return json;
   }
}
