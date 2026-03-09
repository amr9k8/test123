package com.zoho.waf.pii.detector.handler;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import opennlp.tools.util.Span;

public interface PIIHandler {
   Comparator<Span> SPAN_SORT_COMPARATOR = new PIIHandler.PIIHandlerComparator();

   default String handlePII(String data, List<Span> listOfSpan) {
      Collections.sort(listOfSpan, SPAN_SORT_COMPARATOR);
      cleanDuplicatedAndOverlapedSpans(listOfSpan);
      return this.handleData(data, listOfSpan);
   }

   String handleData(String var1, List<Span> var2);

   static void cleanDuplicatedAndOverlapedSpans(List<Span> listOfSpan) {
      int i = 0;
      int j = 1;

      while (i < listOfSpan.size() - 1) {
         Span o1 = listOfSpan.get(i);
         Span o2 = listOfSpan.get(j);
         if (o1.getStart() == o2.getStart()) {
            if (o2.getEnd() == o1.getEnd()) {
               listOfSpan.remove(j);
            } else {
               listOfSpan.set(i, listOfSpan.remove(j));
            }
         } else if (o1.getEnd() == o2.getEnd()) {
            listOfSpan.remove(j);
         } else if (o2.getEnd() < o1.getEnd()) {
            listOfSpan.remove(j);
         } else if (o2.getStart() < o1.getEnd()) {
            Span newSpan = new Span(o1.getStart(), o2.getEnd());
            listOfSpan.remove(j);
            listOfSpan.set(i, newSpan);
         } else {
            j = ++i + 1;
         }
      }
   }

   public static class PIIHandlerComparator implements Comparator<Span> {
      public int compare(Span o1, Span o2) {
         if (o1.getStart() == o2.getStart()) {
            if (o1.getEnd() > o2.getEnd()) {
               return 1;
            } else {
               return o1.getEnd() < o2.getEnd() ? -1 : 0;
            }
         } else {
            return o1.getStart() > o2.getStart() ? 1 : -1;
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compare(Object var1, Object var2) {
         return this.compare((Span)var1, (Span)var2);
      }
   }
}
