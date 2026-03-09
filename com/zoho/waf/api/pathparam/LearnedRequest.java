package com.zoho.waf.api.pathparam;

import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Logger;

public class LearnedRequest implements Cloneable {
   private static final Logger LOGGER = Logger.getLogger(WAFAppHttpAPIConfiguration.class.getName());
   private static int inputLearnThreshold = 5;
   private List<HttpRequestDefinition> requests;
   Set<String> paramsDiscovered;
   Set<String> paramsInCommon;
   Map<Integer, List> learnedValues;
   int learnedCount = 0;

   LearnedRequest(LearnedRequest learnedRequest) {
      this.requests = learnedRequest.requests;
      this.paramsDiscovered = learnedRequest.paramsDiscovered;
      this.paramsInCommon = learnedRequest.paramsInCommon;
      this.learnedValues = learnedRequest.learnedValues;
      this.learnedCount = learnedRequest.learnedCount;
   }

   public LearnedRequest() {
   }

   static void setLearnThreshold(int threshold) {
      inputLearnThreshold = threshold;
   }

   void learn(HttpRequestDefinition request, Map<Integer, Object> pathsegement) throws APIDiscoveryException {
      if (this.learnedCount == inputLearnThreshold) {
         throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.REQUEST_LEARN_THRESHOLD_EXCEEDED);
      } else {
         this.addRequest(request);
         this.discoverParams(request);
         this.updateLearnedValues(pathsegement);
         this.learnedCount++;
      }
   }

   void addRequest(HttpRequestDefinition request) {
      if (this.requests == null) {
         this.requests = new ArrayList<>();
      }

      this.requests.add(request);
   }

   void updateLearnedValues(Map<Integer, Object> resource) {
      if (this.learnedValues == null) {
         this.learnedValues = new HashMap<>();
      }

      for (Entry<Integer, Object> resourceEntry : resource.entrySet()) {
         int key = resourceEntry.getKey();
         Object value = resourceEntry.getValue();
         if (value instanceof String) {
            List<String> values = this.learnedValues.get(key);
            if (values == null) {
               values = new ArrayList<>();
            }

            values.add(value.toString());
            this.learnedValues.put(key, values);
         }
      }
   }

   private void discoverParams(HttpRequestDefinition request) {
      Map<String, String[]> paramMap = request.getParameterMap();
      if (paramMap != null) {
         Set<String> params = paramMap.keySet();
         if (this.paramsInCommon == null) {
            this.paramsInCommon = new HashSet<>();
            this.paramsInCommon.addAll(params);
         } else {
            Set<String> updatedCommonParams = new HashSet<>();

            for (String commonParam : this.paramsInCommon) {
               if (params.contains(commonParam)) {
                  updatedCommonParams.add(commonParam);
               }
            }

            this.paramsInCommon = updatedCommonParams;
         }
      }
   }

   List<String> getLearnedValues(int position) {
      return this.learnedValues.get(position);
   }

   List<HttpRequestDefinition> getLearnedRequest() {
      return this.requests;
   }

   int getParamDiffCount() {
      return this.paramsDiscovered != null && this.paramsInCommon != null ? this.paramsDiscovered.size() - this.paramsInCommon.size() : 0;
   }

   int getCountOfTotalRequestLearned() {
      return this.learnedCount;
   }

   boolean isThresholdReached() {
      return this.learnedCount == inputLearnThreshold;
   }

   void removeLearnedValues() {
      this.requests = null;
      this.paramsDiscovered = null;
      this.paramsInCommon = null;
      this.learnedValues = null;
      this.learnedCount = 0;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      return new LearnedRequest(this);
   }
}
