package com.zoho.toolkit.commons.internal.process;

import com.google.auto.value.AutoValue;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.NonNull;

@AutoValue
public abstract class Exec<R> {
   public abstract List<String> command();

   public abstract Consumer<List<String>> commandLogger();

   public abstract Map<String, String> environment();

   public abstract Optional<File> directory();

   public abstract boolean redirectErrorStream();

   public abstract long timeout();

   public abstract TimeUnit timeUnit();

   public abstract Optional<Supplier<ExecutorService>> executorService();

   public abstract Predicate<Object> processCleaner();

   public abstract Optional<Supplier<StreamHandler<? extends R>>> streamHandler();

   public abstract boolean destroyExecutor();

   public abstract ProcessExecutor<R> executor();

   public abstract Consumer<ProcessResult<R>> resultLogger();

   public ProcessResult<R> execute() throws Exception {
      return this.executor().execute(this);
   }

   public abstract Exec.Builder<R> toBuilder();

   public static <R> Exec.Builder<R> builder(List<String> command) {
      return builder().command(command);
   }

   public static <R> Exec.Builder<R> builder(String... command) {
      return builder().command(command);
   }

   public static <R> Exec.Builder<R> builder() {
      return new AutoValue_Exec.Builder<R>().commandLogger(cmds -> {
      }).environment(Collections.emptyMap()).timeout(0L, TimeUnit.SECONDS).redirectErrorStream(false).destroyExecutor(true).processCleaner(p -> {
         return !(p instanceof Process) || !((Process)p).isAlive();
      }).executor(new JavaProcessExecutor<>());
   }

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder<R> {
      public Exec.Builder<R> command(String... command) {
         this.command(Arrays.asList(command));
         return this;
      }

      public abstract Exec.Builder<R> command(List<String> var1);

      public abstract List<String> command();

      public Exec.Builder<R> logCommand(Logger logger) {
         return this.commandLogger(cmds -> {
            logger.log(Level.INFO, "Going to execute process :: {0}", cmds);
         });
      }

      public abstract Exec.Builder<R> commandLogger(Consumer<List<String>> var1);

      public abstract Map<String, String> environment();

      public Exec.Builder<R> environment(@NonNull Properties properties) {
         Objects.requireNonNull(properties, "properties is marked non-null but is null");
         Map<String, String> environment = new HashMap<>(properties.size());

         for (Entry<Object, Object> entry : properties.entrySet()) {
            String key = String.valueOf(entry.getKey());
            String value = String.valueOf(entry.getValue());
            environment.put(key, value);
         }

         this.environment(environment);
         return this;
      }

      public abstract Exec.Builder<R> environment(Map<String, String> var1);

      public abstract Exec.Builder<R> directory(File var1);

      public Exec.Builder<R> directory(Path directory) {
         return this.directory(directory.toFile());
      }

      public abstract Exec.Builder<R> redirectErrorStream(boolean var1);

      public Exec.Builder<R> timeout(long timeout, TimeUnit timeUnit) {
         return this.timeout(timeout).timeUnit(timeUnit);
      }

      public abstract Exec.Builder<R> timeout(long var1);

      public abstract Exec.Builder<R> timeUnit(TimeUnit var1);

      public Exec.Builder<StreamContent> withContent() {
         return this.streamHandler(() -> {
            return StreamHandlers.streamHandler(ContentHandlers.listContentHandler());
         });
      }

      public Exec.Builder<StreamContent> withContent(Logger logger) {
         return this.streamHandler(() -> {
            return StreamHandlers.streamHandler(ContentHandlers.listContentAndLogHandler(logger));
         });
      }

      public Exec.Builder<Void> logContent(Logger logger) {
         return this.streamHandler(() -> {
            return StreamHandlers.streamHandler(ContentHandlers.logContentHandler(logger));
         });
      }

      public abstract Exec.Builder<R> streamHandler(Supplier<StreamHandler<? extends R>> var1);

      public abstract Exec.Builder<R> processCleaner(Predicate<Object> var1);

      public abstract Exec.Builder<R> executorService(Supplier<ExecutorService> var1);

      public abstract Exec.Builder<R> destroyExecutor(boolean var1);

      public abstract Exec.Builder<R> executor(ProcessExecutor<R> var1);

      public Exec.Builder<R> logResult(Logger logger) {
         return this.resultLogger(result -> {
            logger.log(Level.INFO, "Process Exited With Value :: {0} and Error Status :: {1}", new Object[]{result.exitValue(), result.errorState()});
         });
      }

      public abstract Exec.Builder<R> resultLogger(Consumer<ProcessResult<R>> var1);

      abstract Exec<R> autoBuild();

      public Exec<R> build() {
         List<String> command = this.command();
         if (command == null || command.isEmpty()) {
            throw new IllegalArgumentException("Command to be executed cannot be empty");
         } else if (command.contains(null)) {
            throw new IllegalArgumentException("Command cannot contain null");
         } else {
            this.command(Collections.unmodifiableList(command));
            this.environment(Collections.unmodifiableMap(this.environment()));
            return this.autoBuild();
         }
      }
   }
}
