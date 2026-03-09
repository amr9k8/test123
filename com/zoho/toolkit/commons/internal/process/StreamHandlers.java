package com.zoho.toolkit.commons.internal.process;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.Generated;
import lombok.NonNull;

public class StreamHandlers {
   public static <R> StreamHandlers.Builder<R> builder() {
      return new StreamHandlers.Builder<>();
   }

   private static <R> StreamHandler<R> streamHandler(final StreamHandlers.State<R> state) {
      if (state.readAsBytes) {
         return new StreamHandlers.OutputStreamHandler<R>(state) {
            @Override
            public void onInputStream(Supplier<InputStream> inputStreamSupplier) {
               Consumer<String> consumer = state.contentHandler == null ? s -> {
               } : state.contentHandler::onInputContent;
               this.forStreamErrorCheck(inputStreamSupplier, consumer);
            }

            @Override
            public void onErrorStream(Supplier<InputStream> errorStreamSupplier) {
               Consumer<String> consumer = state.contentHandler == null ? s -> {
               } : state.contentHandler::onErrorContent;
               this.forStreamErrorCheck(errorStreamSupplier, consumer);
            }

            private void forStreamErrorCheck(Supplier<InputStream> streamSupplier, Consumer<String> consumer) {
               try (InputStream inputStream = streamSupplier.get()) {
                  StringBuilder sb = new StringBuilder();

                  for (int read = inputStream.read(); read != -1; read = inputStream.read()) {
                     char data = (char)read;
                     if (data == '\n') {
                        if (sb.length() != 0) {
                           this.logLine(sb, consumer);
                        }

                        sb.setLength(0);
                     } else {
                        sb.append(data);
                        if (state.warningError != null && state.warningError.test(sb)) {
                           this.errorState.errorState(ErrorState.STATE.ERROR);
                        }

                        if (state.fatalError.test(sb)) {
                           this.logLine(sb, consumer);
                           this.errorState.errorState(ErrorState.STATE.ERROR_FATAL);
                           break;
                        }
                     }
                  }
               } catch (IOException var18) {
                  throw new UncheckedIOException(var18);
               }
            }

            private void logLine(StringBuilder sb, Consumer<String> consumer) {
               String line = sb.toString();
               if (line.endsWith("\r") || line.endsWith("\n")) {
                  line = line.substring(0, line.length() - 1);
               }

               consumer.accept(line);
            }
         };
      } else {
         return state.fatalError == null && state.warningError == null ? new StreamHandlers.OutputStreamHandler<R>(state) {
            @Override
            public void onInputStream(Supplier<InputStream> inputStreamSupplier) {
               if (state.contentHandler != null) {
                  StreamHandlers.onStream(inputStreamSupplier, state.contentHandler::onInputContent);
               }
            }

            @Override
            public void onErrorStream(Supplier<InputStream> errorStreamSupplier) {
               if (state.contentHandler != null) {
                  StreamHandlers.onStream(errorStreamSupplier, state.contentHandler::onErrorContent);
               }
            }
         } : new StreamHandlers.OutputStreamHandler<R>(state) {
            private final Consumer<CharSequence> warningErrorConsumer = this.constructConsumer(state.warningError, () -> {
               this.errorState.errorState(ErrorState.STATE.ERROR);
            });
            private final Consumer<CharSequence> fatalErrorConsumer = this.constructConsumer(state.fatalError, () -> {
               this.errorState.errorState(ErrorState.STATE.ERROR_FATAL);
            });
            private final Predicate<String> errorStatePredicate = ignore -> {
               return this.errorState.errorState() != ErrorState.STATE.ERROR_FATAL;
            };

            private Consumer<CharSequence> constructConsumer(Predicate<CharSequence> predicate, Runnable runnable) {
               return line -> {
                  if (predicate != null && predicate.test(line)) {
                     runnable.run();
                  }
               };
            }

            @Override
            public void onInputStream(Supplier<InputStream> inputStreamSupplier) {
               Consumer<String> consumer = state.contentHandler == null ? s -> {
               } : state.contentHandler::onInputContent;
               StreamHandlers.onStream(inputStreamSupplier, consumer, this.warningErrorConsumer, this.fatalErrorConsumer, this.errorStatePredicate);
            }

            @Override
            public void onErrorStream(Supplier<InputStream> errorStreamSupplier) {
               Consumer<String> consumer = state.contentHandler == null ? s -> {
               } : state.contentHandler::onErrorContent;
               StreamHandlers.onStream(errorStreamSupplier, consumer, this.warningErrorConsumer, this.fatalErrorConsumer, this.errorStatePredicate);
            }
         };
      }
   }

   private static void onStream(
      Supplier<InputStream> streamSupplier,
      Consumer<String> consumer,
      Consumer<CharSequence> warningErrorConsumer,
      Consumer<CharSequence> fatalErrorConsumer,
      Predicate<String> errorStatePredicate
   ) {
      try (BufferedReader br = new BufferedReader(new InputStreamReader(streamSupplier.get()))) {
         String line;
         while ((line = br.readLine()) != null) {
            consumer.accept(line);
            warningErrorConsumer.accept(line);
            fatalErrorConsumer.accept(line);
            if (!errorStatePredicate.test(line)) {
               break;
            }
         }
      } catch (IOException var18) {
         throw new UncheckedIOException(var18);
      }
   }

   private static void onStream(Supplier<InputStream> streamSupplier, Consumer<String> consumer) {
      try (BufferedReader br = new BufferedReader(new InputStreamReader(streamSupplier.get()))) {
         br.lines().forEach(consumer);
      } catch (IOException var15) {
         throw new UncheckedIOException(var15);
      }
   }

   private static void writeToOutput(Supplier<OutputStream> outputStreamSupplier, Supplier<byte[]> outputContent) {
      try (OutputStream os = outputStreamSupplier.get()) {
         os.write(outputContent.get());
      } catch (IOException var15) {
         throw new UncheckedIOException(var15);
      }
   }

   public static <R> StreamHandler<R> streamHandler(@NonNull ContentHandler<R> contentHandler) {
      Objects.requireNonNull(contentHandler, "contentHandler is marked non-null but is null");
      StreamHandlers.State<R> state = new StreamHandlers.State<>(null, contentHandler, false, null, null);
      return streamHandler(state);
   }

   private abstract static class AbstractStreamHandler<R> implements StreamHandler<R> {
      protected final ErrorState errorState = new ErrorState();

      private AbstractStreamHandler() {
      }

      @Override
      public void onOutputStream(Supplier<OutputStream> outputStreamSupplier) {
      }

      @Override
      public ErrorState errorState() {
         return this.errorState;
      }

      @Override
      public void cleanup() {
      }
   }

   public static class Builder<R> {
      private Supplier<byte[]> outputContent;
      private ContentHandler<R> contentHandler = ContentHandlers.dummy();
      private boolean readAsBytes = false;
      private Predicate<? extends CharSequence> warningError;
      private Predicate<? extends CharSequence> fatalError;

      public StreamHandlers.Builder<R> outputContent(byte[] bytes) {
         if (bytes != null) {
            this.outputContent = () -> {
               return bytes;
            };
         }

         return this;
      }

      public StreamHandlers.Builder<R> outputContent(String content) {
         return content == null ? this : this.outputContent(content.getBytes(StandardCharsets.UTF_8));
      }

      public StreamHandlers.Builder<R> contentHandler(@NonNull ContentHandler<R> contentHandler) {
         Objects.requireNonNull(contentHandler, "contentHandler is marked non-null but is null");
         this.contentHandler = contentHandler;
         return this;
      }

      public StreamHandlers.Builder<R> readAsBytes(boolean readAsBytes) {
         this.readAsBytes = readAsBytes;
         return this;
      }

      public StreamHandlers.Builder<R> warningError(Predicate<? extends CharSequence> warningError) {
         this.warningError = warningError;
         return this;
      }

      public StreamHandlers.Builder<R> fatalError(Predicate<? extends CharSequence> fatalError) {
         this.fatalError = fatalError;
         return this;
      }

      public StreamHandler<R> build() {
         if (this.readAsBytes && this.fatalError == null) {
            throw new IllegalStateException("readAsBytes should only be used with fatalError");
         } else {
            StreamHandlers.State<R> state = new StreamHandlers.State<>(
               this.outputContent, this.contentHandler, this.readAsBytes, this.warningError, this.fatalError
            );
            return StreamHandlers.streamHandler(state);
         }
      }

      @Generated
      private Builder() {
      }
   }

   private abstract static class OutputStreamHandler<R> extends StreamHandlers.AbstractStreamHandler<R> {
      private final StreamHandlers.State<R> state;

      @Override
      public void onOutputStream(Supplier<OutputStream> outputStreamSupplier) {
         if (this.state.outputContent != null) {
            StreamHandlers.writeToOutput(outputStreamSupplier, this.state.outputContent);
         }
      }

      @Override
      public R result() {
         return this.state.contentHandler == null ? null : this.state.contentHandler.result();
      }

      @Generated
      public OutputStreamHandler(StreamHandlers.State<R> state) {
         this.state = state;
      }
   }

   private static class State<R> {
      private final Supplier<byte[]> outputContent;
      private final ContentHandler<R> contentHandler;
      private final boolean readAsBytes;
      private final Predicate<CharSequence> warningError;
      private final Predicate<CharSequence> fatalError;

      @Generated
      public State(
         Supplier<byte[]> outputContent,
         ContentHandler<R> contentHandler,
         boolean readAsBytes,
         Predicate<CharSequence> warningError,
         Predicate<CharSequence> fatalError
      ) {
         this.outputContent = outputContent;
         this.contentHandler = contentHandler;
         this.readAsBytes = readAsBytes;
         this.warningError = warningError;
         this.fatalError = fatalError;
      }
   }
}
