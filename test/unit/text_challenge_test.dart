import 'dart:math';

import 'package:clock_app/features/text_challenge/sentence_bank.dart';
import 'package:clock_app/features/text_challenge/text_challenge.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  const c = TextChallenge('I am ready to start my day.');

  group('verify', () {
    test('exact sentence passes', () => expect(c.verify('I am ready to start my day.'), true));
    test('capital and small letters do not matter', () {
      expect(c.verify('i am ready to start my day.'), true);
      expect(c.verify('I AM READY TO START MY DAY.'), true);
    });
    test('punctuation does not matter', () {
      expect(c.verify('I am ready to start my day'), true);
      expect(c.verify('I, am ready, to start my day!'), true);
      expect(c.verify('I am ready to start my day।'), true);
      expect(c.verify('I am ready to start my day..'), true);
    });
    test('extra, leading and trailing spaces do not matter', () {
      expect(c.verify('  I am   ready to start my day. '), true);
    });
    test('a misspelled word fails', () => expect(c.verify('I am raedy to start my day.'), false));
    test('a missing word fails', () => expect(c.verify('I am ready to start day.'), false));
    test('an extra word fails', () => expect(c.verify('I am very ready to start my day.'), false));
    test('words must be separated', () => expect(c.verify('I am readyto start my day.'), false));
    test('empty input fails', () {
      expect(c.verify(''), false);
      expect(c.verify('... ,,,'), false);
    });
  });

  group('check (which words are wrong)', () {
    test('reports the misspelled word and what was typed', () {
      final r = c.check('I am raedy to start my day.');
      final bad = r.words.where((w) => w.status != WordStatus.correct).toList();
      expect(bad.single.expected, 'ready');
      expect(bad.single.status, WordStatus.wrong);
      expect(bad.single.typed, 'raedy');
      expect(r.extraWords, isEmpty);
    });

    test('reports a missing word without shifting the rest', () {
      final r = c.check('I am ready to my day.');
      final bad = r.words.where((w) => w.status != WordStatus.correct).toList();
      expect(bad.single.expected, 'start');
      expect(bad.single.status, WordStatus.missing);
    });

    test('reports an extra word', () {
      final r = c.check('I am very ready to start my day.');
      expect(r.extraWords, ['very']);
      expect(r.words.every((w) => w.status == WordStatus.correct), true);
    });

    test('keeps display punctuation on the expected word', () {
      final r = c.check('i am ready to start my dya');
      expect(r.words.last.expected, 'day.');
      expect(r.words.last.status, WordStatus.wrong);
      expect(r.problemCount, 1);
    });

    test('empty input marks every word missing', () {
      final r = c.check('');
      expect(r.words.every((w) => w.status == WordStatus.missing), true);
      expect(r.passed, false);
    });
  });

  test('bank contains the example and several short sentences', () {
    expect(SentenceBank.sentences, contains('I am ready to start my day.'));
    expect(SentenceBank.sentences.length, greaterThanOrEqualTo(10));
    expect(SentenceBank.sentences.toSet().length, SentenceBank.sentences.length);
    for (final s in SentenceBank.sentences) {
      expect(s.length, lessThanOrEqualTo(60), reason: s);
      expect(s, matches(RegExp(r'^[A-Z][A-Za-z ,]+[.]$')), reason: s);
      expect(TextChallenge(s).verify(s.toLowerCase().replaceAll('.', '')), true, reason: s);
    }
  });

  test('random pick is deterministic for a seeded Random', () {
    expect(TextChallenge.random(Random(7)).sentence, TextChallenge.random(Random(7)).sentence);
  });
}
