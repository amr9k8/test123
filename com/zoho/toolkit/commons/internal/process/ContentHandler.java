package com.zoho.toolkit.commons.internal.process;

import java.util.Objects;
import java.util.function.BiFunction;
import lombok.NonNull;

public interface ContentHandler<E> {
   void onInputContent(String var1);

   void onErrorContent(String var1);

   E result();

   default <R, T> ContentHandler<R> andThen(@NonNull final ContentHandler<? extends T> then, @NonNull final BiFunction<E, T, R> merge) {
      Objects.requireNonNull(then, "then is marked non-null but is null");
      Objects.requireNonNull(merge, "merge is marked non-null but is null");
      return new ContentHandler<R>() {
         @Override
         public void onInputContent(String content) {
            ContentHandler.this.onInputContent(content);
            then.onInputContent(content);
         }

         @Override
         public void onErrorContent(String content) {
            ContentHandler.this.onErrorContent(content);
            then.onErrorContent(content);
         }

         @Override
         public R result() {
            E result1 = (E)ContentHandler.this.result();
            T result2 = (T)then.result();
            return merge.apply(result1, result2);
         }
      };
   }
}
