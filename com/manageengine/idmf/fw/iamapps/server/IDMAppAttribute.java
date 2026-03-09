package com.manageengine.idmf.fw.iamapps.server;

public class IDMAppAttribute<T> {
   T attribValue;
   boolean isMultiValued;

   public IDMAppAttribute(T attribVal, boolean isMultiValued) {
      this.attribValue = attribVal;
      this.isMultiValued = isMultiValued;
   }

   public T getAttribValue() {
      return this.attribValue;
   }

   public boolean isMultiValued() {
      return this.isMultiValued;
   }
}
