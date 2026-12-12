import 'dart:math';

import 'sentence_bank.dart';

/// One round of the typing challenge.
class TextChallenge {
  const TextChallenge(this.sentence);

  factory TextChallenge.random([Random? random]) => TextChallenge(SentenceBank.pick(random));

  final String sentence;

  /// Exact match: capitalization, spaces and punctuation all count.
  bool verify(String input) => input == sentence;
}
