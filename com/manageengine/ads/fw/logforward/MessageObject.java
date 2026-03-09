package com.manageengine.ads.fw.logforward;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MessageObject {
   private JSONObject msg;
   private List<String> profiles;
   private Long time;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public MessageObject(JSONObject msg, List profiles) {
      this.msg = msg;
      this.profiles = profiles;
      this.time = null;
   }

   public MessageObject(JSONObject msg, List profiles, Long time) {
      this.msg = msg;
      this.profiles = profiles;
      this.time = time;
   }

   public HashMap getMessage() {
      HashMap<String, String> map = new HashMap<>();

      try {
         Iterator<String> keys = this.msg.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            map.put(key, this.msg.get(key).toString());
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MessageObject.getMessage", (Throwable)var4);
      }

      return map;
   }

   public List<String> getProfiles() {
      return this.profiles;
   }

   public Long getTime() {
      return this.time;
   }
}
