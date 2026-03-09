package com.zoho.toolkit.commons;

import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Generated;
import lombok.NonNull;

public class Closer implements AutoCloseable {
   private final List<Object> autoCloseables = new ArrayList<>();
   private boolean isClosed;

   public static Closer newInstance() {
      return new Closer();
   }

   private void checkClosed() {
      if (this.isClosed) {
         throw new IllegalStateException("Once closed can't be reused");
      }
   }

   public <C extends AutoCloseable> C register(C object) {
      this.checkClosed();
      this.autoCloseables.add(this.weakReference(object));
      return object;
   }

   private WeakReference<AutoCloseable> weakReference(@NonNull AutoCloseable closable) {
      Objects.requireNonNull(closable, "closable is marked non-null but is null");
      return new WeakReference<>(closable);
   }

   @SafeVarargs
   public final <C extends AutoCloseable> C[] register(@NonNull C... objects) {
      Objects.requireNonNull(objects, "objects is marked non-null but is null");
      this.checkClosed();
      Arrays.stream(objects).map(this::weakReference).forEach(this.autoCloseables::add);
      return objects;
   }

   public final <C extends AutoCloseable, L extends Iterable<C>> L register(L objects) {
      this.checkClosed();
      objects.forEach(c -> {
         this.autoCloseables.add(this.weakReference(c));
      });
      return objects;
   }

   public final Runnable onClose(@NonNull Runnable runnable) {
      Objects.requireNonNull(runnable, "runnable is marked non-null but is null");
      this.checkClosed();
      this.autoCloseables.add(runnable);
      return runnable;
   }

   @Override
   public void close() {
      if (!this.isClosed) {
         try {
            List<AutoCloseable> closeables = this.autoCloseables.stream().map(this::getCloseable).filter(Objects::nonNull).collect(Collectors.toList());
            Collections.reverse(closeables);
            close(closeables);
         } finally {
            this.isClosed = true;
            this.autoCloseables.clear();
         }
      }
   }

   private AutoCloseable getCloseable(Object o) {
      return o instanceof Runnable ? () -> {
         ((Runnable)o).run();
      } : (AutoCloseable)((Reference)o).get();
   }

   public static void close(Iterable<? extends AutoCloseable> objects) {
      Exception toThrow = null;

      for (AutoCloseable closeable : objects) {
         if (closeable != null) {
            try {
               closeable.close();
            } catch (Exception var5) {
               if (toThrow == null) {
                  toThrow = var5;
               } else {
                  toThrow.addSuppressed(var5);
               }
            }
         }
      }

      if (toThrow != null) {
         throw new IllegalStateException(toThrow);
      }
   }

   public static void close(AutoCloseable... objects) {
      close(Arrays.asList(objects));
   }

   public static void closeSilently(AutoCloseable... objects) {
      closeSilently(Arrays.asList(objects));
   }

   public static void closeSilently(Iterable<? extends AutoCloseable> objects) {
      for (AutoCloseable closeable : objects) {
         try {
            closeable.close();
         } catch (Exception var4) {
         }
      }
   }

   public static <T extends AutoCloseable, R> R apply(@NonNull Supplier<T> supplier, @NonNull Function<T, R> function) {
      Objects.requireNonNull(supplier, "supplier is marked non-null but is null");
      Objects.requireNonNull(function, "function is marked non-null but is null");

      try (T t = (T)supplier.get()) {
         return function.apply(t);
      } catch (Exception var16) {
         throw new RuntimeException(var16);
      }
   }

   public static <T extends AutoCloseable> void accept(@NonNull Supplier<T> supplier, @NonNull Consumer<T> consumer) {
      Objects.requireNonNull(supplier, "supplier is marked non-null but is null");
      Objects.requireNonNull(consumer, "consumer is marked non-null but is null");

      try (T t = (T)supplier.get()) {
         consumer.accept(t);
      } catch (Exception var15) {
         throw new RuntimeException(var15);
      }
   }

   @Generated
   private Closer() {
   }

   @Generated
   public boolean isClosed() {
      return this.isClosed;
   }

   public interface CloseableResource extends AutoCloseable {
      Closer closer();

      default void onClose(@NonNull Runnable runnable) {
         Objects.requireNonNull(runnable, "runnable is marked non-null but is null");
         this.closer().onClose(runnable);
      }

      @Override
      default void close() {
         this.closer().close();
      }

      default boolean isClosed() {
         return this.closer().isClosed();
      }

      default void checkNotClosed() {
         if (this.isClosed()) {
            throw new IllegalStateException("Resource once closed cannot be reused");
         }
      }
   }
}
