package com.zoho.waf.util;

import com.zoho.waf.core.rule.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class REList {
   private static final Logger LOGGER = Logger.getLogger(REList.class.getName());
   Map<Object, Map<Object, List<Rule>>> prioritizedRules = new HashMap<>();
   List<Rule> sequenceRules = new ArrayList<>();

   public void add(Object priorityKey, List<Object> metaData, Rule rule) {
      if (priorityKey != null && metaData != null) {
         if (!this.prioritizedRules.containsKey(priorityKey)) {
            this.prioritizedRules.put(priorityKey, new HashMap<>());
         }

         Map<Object, List<Rule>> metaVsRule = this.prioritizedRules.get(priorityKey);

         for (Object mdata : metaData) {
            if (!metaVsRule.containsKey(mdata)) {
               metaVsRule.put(mdata, new ArrayList<>());
            }

            metaVsRule.get(mdata).add(rule);
         }
      } else {
         this.sequenceRules.add(rule);
      }
   }

   public Map<Object, Map<Object, List<Rule>>> getPrioritizedRules() {
      return this.prioritizedRules;
   }

   public List<Rule> getSequenceRules() {
      return this.sequenceRules;
   }

   public Map<Object, List<Rule>> getMetaDataByPriority(int priority) {
      return this.prioritizedRules.containsKey(priority) ? this.prioritizedRules.get(priority) : null;
   }

   public List<Rule> getActiveRules(Object priority, Object value) {
      if (this.prioritizedRules.containsKey(priority)) {
         Map<Object, List<Rule>> metadata = this.prioritizedRules.get(priority);
         if (metadata.containsKey(value)) {
            return metadata.get(value);
         }
      }

      return null;
   }
}
