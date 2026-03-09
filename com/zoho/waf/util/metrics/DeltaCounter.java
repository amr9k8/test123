package com.zoho.waf.util.metrics;

import io.micrometer.core.instrument.AbstractMeter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter.Id;

public class DeltaCounter extends AbstractMeter implements Counter {
   private final Counter counter;
   private double previousCount = 0.0;

   public DeltaCounter(Id id, Counter counter) {
      super(id);
      this.counter = counter;
   }

   public void increment(double amount) {
      this.counter.increment(amount);
   }

   public double count() {
      return this.counter.count();
   }

   public double delta() {
      double currentCount = this.count();
      double delta = currentCount - this.previousCount;
      this.previousCount = currentCount;
      return delta;
   }
}
