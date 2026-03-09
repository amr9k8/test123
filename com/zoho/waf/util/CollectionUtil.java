package com.zoho.waf.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class CollectionUtil {
   public static boolean isEmpty(Collection<?> collection) {
      return collection == null || collection.isEmpty();
   }

   public static boolean isNotEmpty(Collection<?> collection) {
      return !isEmpty(collection);
   }

   public static <K> List<K> singleElementList(K element) {
      List<K> list = new ArrayList<>(1);
      list.add(element);
      return list;
   }

   public static <K> List<String> convertToListOfStr(List<K> list) {
      List<String> listAsStr = new ArrayList<>(list.size());

      for (Object obj : list) {
         listAsStr.add(obj.toString());
      }

      return listAsStr;
   }

   public static <E> List<E> objectArrayToList(Object[] array) {
      Objects.requireNonNull(array);
      List<E> list = new ArrayList<>(array.length);

      for (Object obj : array) {
         list.add((E)obj);
      }

      return list;
   }

   public static <E> boolean containsAny(Collection<E> c1, Collection<E> c2) {
      return !Collections.disjoint(c1, c2);
   }

   public static <E> Collection<E> addIfNotNull(Collection<E> collection, E value) {
      if (value == null) {
         return collection;
      } else {
         collection.add(value);
         return collection;
      }
   }

   public static <E> Collection<E> addIfNotNull(Collection<E> collection, Collection<E> value) {
      if (value == null) {
         return collection;
      } else {
         collection.addAll(value);
         return collection;
      }
   }

   public static <E> List<E> toList(Collection<E> collection) {
      return (List<E>)(collection instanceof List ? (List)collection : new ArrayList<>(collection));
   }
}
