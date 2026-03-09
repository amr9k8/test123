package com.adventnet.persistence;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collector;

public class DOCollectors {
   public static Collector<Row, ?, DataObject> toDataObject() {
      return Collector.of(WritableDataObject::new, dataObjectConsumer(), dataObjectCombiner(), dataObjectFinisher());
   }

   public static Collector<Row, ?, DataObject> toReadOnlyDataObject() {
      return Collector.of(WritableDataObject::new, dataObjectConsumer(), dataObjectCombiner(), readOnlyDataObjectFinisher());
   }

   public static Collector<Row, ?, DataObject> toDataObject(Function<DataObject, DataObject> finisher) {
      Objects.requireNonNull(finisher, "finisher should not be null");
      return Collector.of(WritableDataObject::new, dataObjectConsumer(), dataObjectCombiner(), finisher);
   }

   private static BiConsumer<DataObject, Row> dataObjectConsumer() {
      return (dataObject, row) -> {
         ((WritableDataObject)dataObject).addBlindlyWithoutIndex(row, true);
      };
   }

   private static BinaryOperator<DataObject> dataObjectCombiner() {
      return (m1, m2) -> {
         try {
            m1.merge(m2);
            return m1;
         } catch (DataAccessException var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      };
   }

   private static Function<DataObject, DataObject> dataObjectFinisher() {
      return dataObject -> {
         ((WritableDataObject)dataObject).clearOperations();
         ((WritableDataObject)dataObject).indexAllRows();
         return dataObject;
      };
   }

   private static Function<DataObject, DataObject> readOnlyDataObjectFinisher() {
      return dataObject -> {
         ((WritableDataObject)dataObject).clearOperations();
         ((WritableDataObject)dataObject).makeImmutable();
         return dataObject;
      };
   }
}
