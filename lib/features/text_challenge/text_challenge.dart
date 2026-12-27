import 'dart:math';

import 'sentence_bank.dart';

enum WordStatus { correct, wrong, missing }

/// Result for one word of the expected sentence.
class WordResult {
  const WordResult(this.expected, this.status, {this.typed});

  /// The word as displayed in the sentence (with its punctuation).
  final String expected;
  final WordStatus status;

  /// What the user typed in its place (only for [WordStatus.wrong]).
  final String? typed;
}

class ChallengeResult {
  const ChallengeResult(this.words, this.extraWords);

  final List<WordResult> words;

  /// Typed words that do not belong anywhere in the sentence.
  final List<String> extraWords;

  bool get passed => extraWords.isEmpty && words.every((w) => w.status == WordStatus.correct);

  int get problemCount =>
      words.where((w) => w.status != WordStatus.correct).length + extraWords.length;
}

final RegExp _nonLetterOrDigit = RegExp(r'[^\p{L}\p{N}]', unicode: true);
final RegExp _whitespace = RegExp(r'\s+');

/// Lower-cases a word and removes punctuation (. , ! ? ; : ' " - and the Bengali danda, ...).
String normalizeWord(String word) => word.toLowerCase().replaceAll(_nonLetterOrDigit, '');

/// Splits text into words: extra, leading and trailing spaces do not matter, and tokens that
/// are only punctuation are ignored.
List<String> _words(String text) =>
    text.trim().split(_whitespace).where((w) => normalizeWord(w).isNotEmpty).toList();

/// One round of the typing challenge.
///
/// Capital/small letters and punctuation are ignored. Every word still has to be
/// spelled correctly and present, in order.
class TextChallenge {
  const TextChallenge(this.sentence);

  factory TextChallenge.random([Random? random]) => TextChallenge(SentenceBank.pick(random));

  final String sentence;

  bool verify(String input) => check(input).passed;

  /// Word-by-word comparison, used to tell the user which words are wrong.
  ChallengeResult check(String input) {
    final shown = _words(sentence);
    final expected = shown.map(normalizeWord).toList();
    final typedRaw = _words(input);
    final typed = typedRaw.map(normalizeWord).toList();

    // Longest common subsequence of words = the words that are right and in place.
    final n = expected.length, m = typed.length;
    final dp = List.generate(n + 1, (_) => List<int>.filled(m + 1, 0));
    for (var i = n - 1; i >= 0; i--) {
      for (var j = m - 1; j >= 0; j--) {
        dp[i][j] = expected[i] == typed[j] ? dp[i + 1][j + 1] + 1 : max(dp[i + 1][j], dp[i][j + 1]);
      }
    }
    final matches = <(int, int)>[];
    var i = 0, j = 0;
    while (i < n && j < m) {
      if (expected[i] == typed[j]) {
        matches.add((i, j));
        i++;
        j++;
      } else if (dp[i + 1][j] >= dp[i][j + 1]) {
        i++;
      } else {
        j++;
      }
    }
    matches.add((n, m)); // sentinel closes the last gap

    final results = <WordResult>[];
    final extra = <String>[];
    var ei = 0, tj = 0;
    for (final (mi, mj) in matches) {
      final gapE = mi - ei, gapT = mj - tj;
      for (var k = 0; k < max(gapE, gapT); k++) {
        if (k < gapE && k < gapT) {
          results.add(WordResult(shown[ei + k], WordStatus.wrong, typed: typedRaw[tj + k]));
        } else if (k < gapE) {
          results.add(WordResult(shown[ei + k], WordStatus.missing));
        } else {
          extra.add(typedRaw[tj + k]);
        }
      }
      if (mi < n) results.add(WordResult(shown[mi], WordStatus.correct));
      ei = mi + 1;
      tj = mj + 1;
    }
    return ChallengeResult(results, extra);
  }
}
