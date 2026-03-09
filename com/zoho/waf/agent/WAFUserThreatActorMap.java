package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFUserThreatActorMap {
   private static final Logger LOGGER = Logger.getLogger(WAFUserThreatActorMap.class.getName());
   private Map<Long, WAFUserThreatActor> userMap;
   private Map<Long, Long> users;

   public void init(Collection<DataFormat> data) throws WAFAgentException {
      for (DataFormat userThreatActorData : data) {
         WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
         this.add(userThreatActor);
      }
   }

   private void init() throws WAFAgentException {
      if (this.userMap != null) {
         Map<Long, WAFUserThreatActor> storedUserMap = this.userMap;
         this.userMap = null;

         for (Entry<Long, WAFUserThreatActor> userThreatActorEntry : storedUserMap.entrySet()) {
            WAFUserThreatActor userThreatActor = userThreatActorEntry.getValue();
            this.add(userThreatActor);
         }
      }
   }

   public void add(WAFUserThreatActor user) throws WAFAgentException {
      if (this.userMap == null) {
         this.userMap = new HashMap<>();
      }

      this.userMap.put(user.getThreatId(), user);
      if (user.getStatus()) {
         this.addToMap(user);
      }
   }

   private void addToMap(WAFUserThreatActor user) {
      if (this.users == null) {
         this.users = new HashMap<>();
      }

      this.users.put(user.getThreatId(), user.getUser());
   }

   public void update(WAFUserThreatActor userThreatActor) throws WAFAgentException {
      long threatActorID = userThreatActor.getThreatId();
      if (this.userMap == null) {
         LOGGER.log(Level.SEVERE, "User threat actor is null so cannot update");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_MODIFY_FAILED);
      } else {
         WAFUserThreatActor storedUser = this.userMap.get(threatActorID);
         if (storedUser == null) {
            LOGGER.log(Level.SEVERE, "User threat actor map doesnot contain an entry for the threat user : {0}", threatActorID);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_MODIFY_FAILED);
         } else {
            this.userMap.put(threatActorID, userThreatActor);
            this.init();
         }
      }
   }

   public void remove(WAFUserThreatActor userThreatActor) throws WAFAgentException {
      long threatActorID = userThreatActor.getThreatId();
      if (this.userMap == null) {
         LOGGER.log(Level.SEVERE, "user threat actor is null so cannot delete");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_DELETE_FAILED);
      } else {
         WAFUserThreatActor storedUser = this.userMap.get(threatActorID);
         if (storedUser == null) {
            LOGGER.log(Level.SEVERE, "user threat actor map doesnot contain an entry for the threat user : {0}", threatActorID);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_DELETE_FAILED);
         } else {
            this.userMap.remove(threatActorID);
            this.init();
         }
      }
   }

   public boolean contains(long userID) {
      return this.users != null && this.users.values().contains(userID);
   }

   Map<Long, WAFUserThreatActor> getUserThreatActorMap() {
      return this.userMap;
   }

   WAFUserThreatActor getUserThreatActor(long userID) {
      if (this.users != null) {
         for (Entry<Long, Long> userEntry : this.users.entrySet()) {
            if (userEntry.getValue() == userID) {
               return this.userMap.get(userEntry.getKey());
            }
         }
      }

      return null;
   }

   public Collection<DataFormat> getData(FormatFactory formatter) {
      Collection<DataFormat> data = new ArrayList<>();
      if (this.userMap != null) {
         for (Entry<Long, WAFUserThreatActor> userEntry : this.userMap.entrySet()) {
            data.add(userEntry.getValue().getData(formatter));
         }
      }

      return data;
   }
}
