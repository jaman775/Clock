import 'dart:math';

import 'package:clock_app/features/text_challenge/sentence_bank.dart';
import 'package:clock_app/features/text_challenge/text_challenge.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  const c = TextChallenge('I am ready to start my day.');

  test('exact sentence passes', () => expect(c.verify('I am ready to start my day.'), true));
  test('capitalization matters', () => expect(c.verify('i am ready to start my day.'), false));
  test('punctuation matters', () => expect(c.verify('I am ready to start my day'), false));
  test('spaces matter', () {
    expect(c.verify('I am ready to start my day. '), false);
    expect(c.verify('I am  ready to start my day.'), false);
    expect(c.verify(' I am ready to start my day.'), false);
  });
  test('empty input fails', () => expect(c.verify(''), false));

  test('bank contains the example and several short sentences', () {
    expect(SentenceBank.sentences, contains('I am ready to start my day.'));
    expect(SentenceBank.sentences.length, greaterThanOrEqualTo(10));
    expect(SentenceBank.sentences.toSet().length, SentenceBank.sentences.length);
    for (final s in SentenceBank.sentences) {
      expect(s.length, lessThanOrEqualTo(60), reason: s);
      expect(s, matches(RegExp(r'^[A-Z][A-Za-z ,]+[.]$')), reason: s);
    }
  });

  test('random pick is deterministic for a seeded Random', () {
    expect(TextChallenge.random(Random(7)).sentence, TextChallenge.random(Random(7)).sentence);
  });
}
