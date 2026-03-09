package com.adventnet.db.schema.analyze;

public class SchemaComparatorBuilder extends SchemaComparatorBuilderBase<SchemaComparatorBuilder> {
   public static SchemaComparatorBuilder config() {
      return new SchemaComparatorBuilder();
   }

   public SchemaComparatorBuilder() {
      super(new SchemaComparatorObject());
   }

   public SchemaComparatorObject build() {
      return this.getInstance();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public SchemaComparatorObject getInstance() {
      return super.getInstance();
   }
}
