package com.zoho.toolkit.commons.internal.process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;
import lombok.Generated;

public final class ContentHandlers {
   public static ContentHandler<StreamContent> listContentAndLogHandler(Logger logger) {
      return listContentHandler().andThen(logContentHandler(logger), (streamContent, unused) -> {
         return streamContent;
      });
   }

   public static ContentHandler<StreamContent> listContentHandler() {
      return new ContentHandler<StreamContent>() {
         private final List<String> inputContent = new ArrayList<>();
         private final List<String> errorContent = new ArrayList<>();

         @Override
         public void onInputContent(String content) {
            this.inputContent.add(content);
         }

         @Override
         public void onErrorContent(String content) {
            this.errorContent.add(content);
         }

         public StreamContent result() {
            return new StreamContentImpl(Collections.unmodifiableList(this.inputContent), Collections.unmodifiableList(this.errorContent));
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         public Object result() {
            return this.result();
         }
      };
   }

   public static ContentHandler<Void> logContentHandler(final Logger logger) {
      return new ContentHandler<Void>() {
         @Override
         public void onInputContent(String content) {
            logger.info(content);
         }

         @Override
         public void onErrorContent(String content) {
            logger.warning(content);
         }

         public Void result() {
            return null;
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         public Object result() {
            return this.result();
         }
      };
   }

   public static <R> ContentHandler<R> dummy() {
      return new ContentHandler<R>() {
         @Override
         public void onInputContent(String content) {
         }

         @Override
         public void onErrorContent(String content) {
         }

         @Override
         public R result() {
            return null;
         }
      };
   }

   @Generated
   private ContentHandlers() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
