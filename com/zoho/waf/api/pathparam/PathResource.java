package com.zoho.waf.api.pathparam;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.http.WAFAppAPIPathParam;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.containers.Tuple;
import com.zoho.waf.util.wrapper.TimedPatternMatcherFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class PathResource implements Cloneable {
   private static final Logger LOGGER = Logger.getLogger(PathResource.class.getName());
   static final String DEFAULT_PATHPARAM_NAME = "pathParam_";
   private WAFAgentProxy agentProxy = null;
   private String path;
   private Map<Integer, Object> resourceMap;
   List<Integer> pathParamIndexes;
   private int pathParamCount;
   private int resourceCount;
   private LearnedRequest learnedRequest;

   public PathResource(Map<Integer, Object> resourceMap, List<Integer> pathParamIndexes, WAFAgentProxy agentProxy) {
      this.resourceMap = resourceMap;
      this.pathParamIndexes = pathParamIndexes;
      if (pathParamIndexes != null) {
         this.pathParamCount = pathParamIndexes.size();
      }

      this.resourceCount = resourceMap.size();
      this.updatePath();
      this.agentProxy = agentProxy;
   }

   private PathResource(PathResource pathResource) throws CloneNotSupportedException {
      this.path = pathResource.path;
      this.resourceMap = new ConcurrentHashMap<>(pathResource.resourceMap);
      this.pathParamIndexes = Collections.synchronizedList(new ArrayList<>(pathResource.pathParamIndexes));
      if (pathResource.learnedRequest != null) {
         this.learnedRequest = (LearnedRequest)pathResource.learnedRequest.clone();
      }

      this.pathParamCount = pathResource.pathParamCount;
      this.resourceCount = pathResource.resourceCount;
      this.agentProxy = pathResource.agentProxy;
   }

   boolean validatePathParam(Map<Integer, String> inputResourceMap) {
      boolean isMatch = false;

      for (int index : this.pathParamIndexes) {
         Tuple<String, WAFAppAPIPathParam> pathParamTuple = (Tuple<String, WAFAppAPIPathParam>)this.resourceMap.get(index);
         String value = inputResourceMap.get(index);
         isMatch = validatePathParam(pathParamTuple, value);
         if (!isMatch) {
            return isMatch;
         }
      }

      return isMatch;
   }

   public Pattern getIDRegex() {
      return this.agentProxy.getAPIDiscoveryIDRegex();
   }

   public Pattern getResourceRegex() {
      return this.agentProxy.getAPIDiscoveryResourceRegex();
   }

   public List<String> getFeatureNames() {
      return this.agentProxy.getAPIDiscoveryFeatureList();
   }

   static boolean validatePathParam(Tuple<String, WAFAppAPIPathParam> resourceTuple, String value) {
      WAFAppAPIPathParam pathParam = resourceTuple.t2();
      String identifierSymbol = resourceTuple.t1();
      String pathParamStr = value;
      if (identifierSymbol != null) {
         if (!value.startsWith(identifierSymbol)) {
            return false;
         }

         pathParamStr = value.substring(identifierSymbol.length());
      }

      if (pathParam != null) {
         Pattern referencePattern = pathParam.getNamePattern();

         try {
            return TimedPatternMatcherFactory.matcher(referencePattern, pathParamStr).matches();
         } catch (Exception var7) {
            LOGGER.log(Level.WARNING, "Exception : ", var7.getMessage());
            return false;
         }
      } else {
         return true;
      }
   }

   List<PathResource> learn(HttpRequestDefinition request, Map<Integer, Object> inputResourceMap) throws APIDiscoveryException {
      if (inputResourceMap == null) {
         LOGGER.log(Level.SEVERE, "Input resource map is null so cannot learn an API");
         throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.EMPTY_RESOURCE_MAP);
      } else if (inputResourceMap.size() != this.resourceCount) {
         LOGGER.log(
            Level.SEVERE,
            "resource size mismatch input resourceount {0} , stired resource count {1}",
            new Object[]{inputResourceMap.size(), this.resourceCount}
         );
         throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.RESOURCE_MAP_SIZE_MISMATCH);
      } else {
         if (this.learnedRequest == null) {
            this.learnedRequest = new LearnedRequest();
         }

         if (this.learnedRequest.isThresholdReached()) {
            List<PathResource> newPathResources = this.createNewPathResource(this, 0, this.learnedRequest);
            if (newPathResources != null) {
               return newPathResources;
            }
         } else {
            for (Entry<Integer, Object> inputResourceEntry : inputResourceMap.entrySet()) {
               int position = inputResourceEntry.getKey();
               Object inputResource = inputResourceEntry.getValue();
               Object storedResource = this.resourceMap.get(position);
               if (storedResource instanceof String && !storedResource.equals(inputResource) && !this.getFeatureNames().contains(inputResource)) {
                  Pattern reference = null;
                  String resourceString = (String)storedResource;
                  Tuple<String, WAFAppAPIPathParam> resourceTuple = null;
                  boolean isSpecialCharPresent = false;
                  if (resourceString.startsWith(":")) {
                     resourceString.substring(":".length(), resourceString.length());
                     isSpecialCharPresent = true;
                  }

                  if (this.getIDRegex().matcher(resourceString).matches()) {
                     reference = this.getIDRegex();
                  } else {
                     if (!this.getResourceRegex().matcher(resourceString).matches()) {
                        return null;
                     }

                     reference = this.getResourceRegex();
                  }

                  WAFAppAPIPathParam newPathParam = new WAFAppAPIPathParam("pathParam_" + position, reference);
                  if (isSpecialCharPresent) {
                     resourceTuple = new Tuple<>(":", newPathParam);
                  } else {
                     resourceTuple = new Tuple<>(null, newPathParam);
                  }

                  this.resourceMap.put(position, resourceTuple);
                  this.updatePath();
                  this.pathParamCount++;
                  if (this.pathParamIndexes == null) {
                     this.pathParamIndexes = Collections.synchronizedList(new ArrayList<>(2));
                  }

                  this.pathParamIndexes.add(position);
               }
            }

            this.learnedRequest.learn(request, inputResourceMap);
         }

         return null;
      }
   }

   private List<PathResource> createNewPathResource(PathResource pathResource, int currentIndex, LearnedRequest learnedReq) throws APIDiscoveryException {
      if (pathResource.pathParamCount <= 1) {
         return null;
      } else {
         List<PathResource> generatedPathResource = Collections.synchronizedList(new ArrayList<>(1));

         for (int i = currentIndex; i < pathResource.getResourceCount(); i++) {
            if (pathResource.pathParamIndexes != null && pathResource.pathParamIndexes.contains(i)) {
               List<String> learnedValues = learnedReq.getLearnedValues(i);
               if (learnedValues != null) {
                  for (String learnedvalue : learnedValues) {
                     if (!this.getIDRegex().matcher(learnedvalue).matches()) {
                        try {
                           PathResource newPathResource = (PathResource)pathResource.clone();
                           newPathResource.addResource(i, learnedvalue);
                           generatedPathResource.add(newPathResource);
                           if (newPathResource.getResourceCount() > i) {
                              List<PathResource> newPathResources = this.createNewPathResource(newPathResource, i + 1, learnedReq);
                              if (newPathResources != null) {
                                 generatedPathResource.addAll(newPathResources);
                              }
                           }
                        } catch (CloneNotSupportedException var11) {
                           LOGGER.log(Level.SEVERE, "Path resource clone failed with excetion {0}", var11.getMessage());
                           throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.PATH_RESOURCE_CLONE_FAILED, var11);
                        }
                     }
                  }
               }
            }
         }

         return generatedPathResource;
      }
   }

   void addResource(int index, String learnedvalue) {
      this.resourceMap.put(index, learnedvalue);
      if (this.pathParamIndexes != null && this.pathParamIndexes.contains(index)) {
         this.pathParamIndexes.remove(this.pathParamIndexes.indexOf(index));
         this.pathParamCount--;
      }

      this.updatePath();
   }

   private void updatePath() {
      StringBuilder pathBuilder = new StringBuilder();

      for (Entry<Integer, Object> resourceMapEntry : this.resourceMap.entrySet()) {
         Object resource = resourceMapEntry.getValue();
         if (resource instanceof String) {
            pathBuilder.append("/").append(resource);
         } else {
            Tuple<String, WAFAppAPIPathParam> resourceTuple = (Tuple<String, WAFAppAPIPathParam>)resource;
            String specialChar = resourceTuple.t1();
            String pathParamName = resourceTuple.t2().getName();
            pathBuilder.append("/");
            if (specialChar != null) {
               pathBuilder.append(specialChar);
            }

            pathBuilder.append("${").append(pathParamName).append("}");
         }
      }

      this.path = pathBuilder.toString().substring(0, pathBuilder.length());
   }

   int getResourceCount() {
      return this.resourceCount;
   }

   LearnedRequest getLearnedRequest() {
      return this.learnedRequest;
   }

   void setLearnedRequest(LearnedRequest learnedRequest) {
      this.learnedRequest = learnedRequest;
   }

   Map<Integer, Object> getResourceMap() {
      return this.resourceMap;
   }

   String getPath() {
      return this.path;
   }

   Map<String, WAFAppAPIPathParam> getPathParamMap() {
      Map<String, WAFAppAPIPathParam> pathParamMap = new ConcurrentHashMap<>();

      for (int index : this.pathParamIndexes) {
         Tuple<String, WAFAppAPIPathParam> pathParamTuple = (Tuple<String, WAFAppAPIPathParam>)this.resourceMap.get(index);
         WAFAppAPIPathParam pathParam = pathParamTuple.t2();
         pathParamMap.put(pathParam.getName(), pathParam);
      }

      return pathParamMap;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      return new PathResource(this);
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && this.getClass() == obj.getClass()) {
         PathResource pathResource = (PathResource)obj;
         return this.resourceMap != null ? this.resourceMap.equals(pathResource.resourceMap) : pathResource.resourceMap == null;
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.resourceMap);
   }
}
