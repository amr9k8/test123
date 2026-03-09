package com.zoho.waf.util.collection;

import com.zoho.waf.util.CollectionUtil;
import com.zoho.waf.util.counter.AtomicCyclicCounter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RoundRobinList<E> {
   private static final Logger LOGGER = Logger.getLogger(RoundRobinList.class.getName());
   private List<E> elements;
   private AtomicCyclicCounter counter;

   public RoundRobinList(List<E> elements) {
      this.elements = elements;
      this.counter = new AtomicCyclicCounter(elements.size());
   }

   public RoundRobinList(E element) {
      this(CollectionUtil.singleElementList(element));
   }

   public void add(E element) {
      this.elements.add(element);
      this.counter.setMaxValue(this.elements.size());
   }

   public E getNext() {
      try {
         return this.elements.get(this.counter.getNext());
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Unexpected exception so resetting and trying", (Throwable)var2);
         return this.elements.get(this.counter.resetAndGetNext());
      }
   }

   public boolean contains(E element) {
      return this.elements.contains(element);
   }

   public int size() {
      return this.elements.size();
   }

   public List<E> getList() {
      return this.elements;
   }

   @Override
   public String toString() {
      return this.elements.toString();
   }
}
