import 'dart:developer' as developer;

void logInfo(String tag, String message) => developer.log(message, name: tag);

void logError(String tag, Object error, [StackTrace? stack]) => developer.log(
      'error: $error',
      name: tag,
      error: error,
      stackTrace: stack,
      level: 1000,
    );
