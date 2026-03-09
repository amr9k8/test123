package com.zoho.toolkit.commons.internal.process;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class AutoValue_Exec<R> extends Exec<R> {
   private final List<String> command;
   private final Consumer<List<String>> commandLogger;
   private final Map<String, String> environment;
   private final Optional<File> directory;
   private final boolean redirectErrorStream;
   private final long timeout;
   private final TimeUnit timeUnit;
   private final Optional<Supplier<ExecutorService>> executorService;
   private final Predicate<Object> processCleaner;
   private final Optional<Supplier<StreamHandler<? extends R>>> streamHandler;
   private final boolean destroyExecutor;
   private final ProcessExecutor<R> executor;
   private final Consumer<ProcessResult<R>> resultLogger;

   private AutoValue_Exec(
      List<String> command,
      Consumer<List<String>> commandLogger,
      Map<String, String> environment,
      Optional<File> directory,
      boolean redirectErrorStream,
      long timeout,
      TimeUnit timeUnit,
      Optional<Supplier<ExecutorService>> executorService,
      Predicate<Object> processCleaner,
      Optional<Supplier<StreamHandler<? extends R>>> streamHandler,
      boolean destroyExecutor,
      ProcessExecutor<R> executor,
      Consumer<ProcessResult<R>> resultLogger
   ) {
      this.command = command;
      this.commandLogger = commandLogger;
      this.environment = environment;
      this.directory = directory;
      this.redirectErrorStream = redirectErrorStream;
      this.timeout = timeout;
      this.timeUnit = timeUnit;
      this.executorService = executorService;
      this.processCleaner = processCleaner;
      this.streamHandler = streamHandler;
      this.destroyExecutor = destroyExecutor;
      this.executor = executor;
      this.resultLogger = resultLogger;
   }

   @Override
   public List<String> command() {
      return this.command;
   }

   @Override
   public Consumer<List<String>> commandLogger() {
      return this.commandLogger;
   }

   @Override
   public Map<String, String> environment() {
      return this.environment;
   }

   @Override
   public Optional<File> directory() {
      return this.directory;
   }

   @Override
   public boolean redirectErrorStream() {
      return this.redirectErrorStream;
   }

   @Override
   public long timeout() {
      return this.timeout;
   }

   @Override
   public TimeUnit timeUnit() {
      return this.timeUnit;
   }

   @Override
   public Optional<Supplier<ExecutorService>> executorService() {
      return this.executorService;
   }

   @Override
   public Predicate<Object> processCleaner() {
      return this.processCleaner;
   }

   @Override
   public Optional<Supplier<StreamHandler<? extends R>>> streamHandler() {
      return this.streamHandler;
   }

   @Override
   public boolean destroyExecutor() {
      return this.destroyExecutor;
   }

   @Override
   public ProcessExecutor<R> executor() {
      return this.executor;
   }

   @Override
   public Consumer<ProcessResult<R>> resultLogger() {
      return this.resultLogger;
   }

   @Override
   public String toString() {
      return "Exec{command="
         + this.command
         + ", commandLogger="
         + this.commandLogger
         + ", environment="
         + this.environment
         + ", directory="
         + this.directory
         + ", redirectErrorStream="
         + this.redirectErrorStream
         + ", timeout="
         + this.timeout
         + ", timeUnit="
         + this.timeUnit
         + ", executorService="
         + this.executorService
         + ", processCleaner="
         + this.processCleaner
         + ", streamHandler="
         + this.streamHandler
         + ", destroyExecutor="
         + this.destroyExecutor
         + ", executor="
         + this.executor
         + ", resultLogger="
         + this.resultLogger
         + "}";
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof Exec)) {
         return false;
      } else {
         Exec<?> that = (Exec<?>)o;
         return this.command.equals(that.command())
            && this.commandLogger.equals(that.commandLogger())
            && this.environment.equals(that.environment())
            && this.directory.equals(that.directory())
            && this.redirectErrorStream == that.redirectErrorStream()
            && this.timeout == that.timeout()
            && this.timeUnit.equals(that.timeUnit())
            && this.executorService.equals(that.executorService())
            && this.processCleaner.equals(that.processCleaner())
            && this.streamHandler.equals(that.streamHandler())
            && this.destroyExecutor == that.destroyExecutor()
            && this.executor.equals(that.executor())
            && this.resultLogger.equals(that.resultLogger());
      }
   }

   @Override
   public int hashCode() {
      int h$ = 1;
      h$ *= 1000003;
      h$ ^= this.command.hashCode();
      h$ *= 1000003;
      h$ ^= this.commandLogger.hashCode();
      h$ *= 1000003;
      h$ ^= this.environment.hashCode();
      h$ *= 1000003;
      h$ ^= this.directory.hashCode();
      h$ *= 1000003;
      h$ ^= this.redirectErrorStream ? 1231 : 1237;
      h$ *= 1000003;
      h$ ^= (int)(this.timeout >>> 32 ^ this.timeout);
      h$ *= 1000003;
      h$ ^= this.timeUnit.hashCode();
      h$ *= 1000003;
      h$ ^= this.executorService.hashCode();
      h$ *= 1000003;
      h$ ^= this.processCleaner.hashCode();
      h$ *= 1000003;
      h$ ^= this.streamHandler.hashCode();
      h$ *= 1000003;
      h$ ^= this.destroyExecutor ? 1231 : 1237;
      h$ *= 1000003;
      h$ ^= this.executor.hashCode();
      h$ *= 1000003;
      return h$ ^ this.resultLogger.hashCode();
   }

   @Override
   public Exec.Builder<R> toBuilder() {
      return new AutoValue_Exec.Builder<>(this);
   }

   static final class Builder<R> extends Exec.Builder<R> {
      private List<String> command;
      private Consumer<List<String>> commandLogger;
      private Map<String, String> environment;
      private Optional<File> directory = Optional.empty();
      private Boolean redirectErrorStream;
      private Long timeout;
      private TimeUnit timeUnit;
      private Optional<Supplier<ExecutorService>> executorService = Optional.empty();
      private Predicate<Object> processCleaner;
      private Optional<Supplier<StreamHandler<? extends R>>> streamHandler = Optional.empty();
      private Boolean destroyExecutor;
      private ProcessExecutor<R> executor;
      private Consumer<ProcessResult<R>> resultLogger;

      Builder() {
      }

      private Builder(Exec<R> source) {
         this.command = source.command();
         this.commandLogger = source.commandLogger();
         this.environment = source.environment();
         this.directory = source.directory();
         this.redirectErrorStream = source.redirectErrorStream();
         this.timeout = source.timeout();
         this.timeUnit = source.timeUnit();
         this.executorService = source.executorService();
         this.processCleaner = source.processCleaner();
         this.streamHandler = source.streamHandler();
         this.destroyExecutor = source.destroyExecutor();
         this.executor = source.executor();
         this.resultLogger = source.resultLogger();
      }

      @Override
      public Exec.Builder<R> command(List<String> command) {
         if (command == null) {
            throw new NullPointerException("Null command");
         } else {
            this.command = command;
            return this;
         }
      }

      @Override
      public List<String> command() {
         if (this.command == null) {
            throw new IllegalStateException("Property \"command\" has not been set");
         } else {
            return this.command;
         }
      }

      @Override
      public Exec.Builder<R> commandLogger(Consumer<List<String>> commandLogger) {
         if (commandLogger == null) {
            throw new NullPointerException("Null commandLogger");
         } else {
            this.commandLogger = commandLogger;
            return this;
         }
      }

      @Override
      public Exec.Builder<R> environment(Map<String, String> environment) {
         if (environment == null) {
            throw new NullPointerException("Null environment");
         } else {
            this.environment = environment;
            return this;
         }
      }

      @Override
      public Map<String, String> environment() {
         if (this.environment == null) {
            throw new IllegalStateException("Property \"environment\" has not been set");
         } else {
            return this.environment;
         }
      }

      @Override
      public Exec.Builder<R> directory(File directory) {
         this.directory = Optional.of(directory);
         return this;
      }

      @Override
      public Exec.Builder<R> redirectErrorStream(boolean redirectErrorStream) {
         this.redirectErrorStream = redirectErrorStream;
         return this;
      }

      @Override
      public Exec.Builder<R> timeout(long timeout) {
         this.timeout = timeout;
         return this;
      }

      @Override
      public Exec.Builder<R> timeUnit(TimeUnit timeUnit) {
         if (timeUnit == null) {
            throw new NullPointerException("Null timeUnit");
         } else {
            this.timeUnit = timeUnit;
            return this;
         }
      }

      @Override
      public Exec.Builder<R> executorService(Supplier<ExecutorService> executorService) {
         this.executorService = Optional.of(executorService);
         return this;
      }

      @Override
      public Exec.Builder<R> processCleaner(Predicate<Object> processCleaner) {
         if (processCleaner == null) {
            throw new NullPointerException("Null processCleaner");
         } else {
            this.processCleaner = processCleaner;
            return this;
         }
      }

      @Override
      public Exec.Builder<R> streamHandler(Supplier<StreamHandler<? extends R>> streamHandler) {
         this.streamHandler = Optional.of(streamHandler);
         return this;
      }

      @Override
      public Exec.Builder<R> destroyExecutor(boolean destroyExecutor) {
         this.destroyExecutor = destroyExecutor;
         return this;
      }

      @Override
      public Exec.Builder<R> executor(ProcessExecutor<R> executor) {
         if (executor == null) {
            throw new NullPointerException("Null executor");
         } else {
            this.executor = executor;
            return this;
         }
      }

      @Override
      public Exec.Builder<R> resultLogger(Consumer<ProcessResult<R>> resultLogger) {
         if (resultLogger == null) {
            throw new NullPointerException("Null resultLogger");
         } else {
            this.resultLogger = resultLogger;
            return this;
         }
      }

      @Override
      Exec<R> autoBuild() {
         if (this.command != null
            && this.commandLogger != null
            && this.environment != null
            && this.redirectErrorStream != null
            && this.timeout != null
            && this.timeUnit != null
            && this.processCleaner != null
            && this.destroyExecutor != null
            && this.executor != null
            && this.resultLogger != null) {
            return new AutoValue_Exec<>(
               this.command,
               this.commandLogger,
               this.environment,
               this.directory,
               this.redirectErrorStream,
               this.timeout,
               this.timeUnit,
               this.executorService,
               this.processCleaner,
               this.streamHandler,
               this.destroyExecutor,
               this.executor,
               this.resultLogger
            );
         } else {
            StringBuilder missing = new StringBuilder();
            if (this.command == null) {
               missing.append(" command");
            }

            if (this.commandLogger == null) {
               missing.append(" commandLogger");
            }

            if (this.environment == null) {
               missing.append(" environment");
            }

            if (this.redirectErrorStream == null) {
               missing.append(" redirectErrorStream");
            }

            if (this.timeout == null) {
               missing.append(" timeout");
            }

            if (this.timeUnit == null) {
               missing.append(" timeUnit");
            }

            if (this.processCleaner == null) {
               missing.append(" processCleaner");
            }

            if (this.destroyExecutor == null) {
               missing.append(" destroyExecutor");
            }

            if (this.executor == null) {
               missing.append(" executor");
            }

            if (this.resultLogger == null) {
               missing.append(" resultLogger");
            }

            throw new IllegalStateException("Missing required properties:" + missing);
         }
      }
   }
}
