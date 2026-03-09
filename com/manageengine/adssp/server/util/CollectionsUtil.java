package com.manageengine.adssp.server.util;

import com.manageengine.adssp.server.exception.ADSSPException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class CollectionsUtil {
   public static <T> boolean isUnique(Collection<T> collection) {
      HashSet<T> valueSet = new HashSet<>();
      Iterator<T> iterator = collection.iterator();

      while (iterator.hasNext()) {
         if (!valueSet.add(iterator.next())) {
            return false;
         }
      }

      return true;
   }

   public static <T> void checkForDuplicates(Collection<T> collection) throws ADSSPException {
      if (!isUnique(collection)) {
         throw new ADSSPException("adssp.common.error.inavlid_request");
      }
   }

   public static <T> boolean isOrdered(List<T> sourceList, T[] targetArray) {
      if (sourceList != null && targetArray != null && sourceList.size() == targetArray.length) {
         int i = 0;

         for (T value : sourceList) {
            if (!value.equals(targetArray[i++])) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static <T> void checkForOrder(List<T> sourceList, T[] targetArray) throws ADSSPException {
      if (!isOrdered(sourceList, targetArray)) {
         throw new ADSSPException("adssp.common.error.inavlid_request");
      }
   }

   public static List getJSONObjectValuesAsList(JSONArray input, String key) {
      List list = new ArrayList();

      for (int i = 0; i < input.length(); i++) {
         Object object = input.get(i);
         if (!(object instanceof JSONObject)) {
            throw new IllegalArgumentException();
         }

         JSONObject jsonObject = input.getJSONObject(i);
         if (jsonObject.has(key)) {
            list.add(jsonObject.opt(key));
         }
      }

      return list;
   }
}
