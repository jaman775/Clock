import 'dart:math';

/// Built-in sentences for the Random Text Typing dismissal mode.
/// Kept short and in plain ASCII so they are easy to type on any keyboard.
class SentenceBank {
  SentenceBank._();

  static const List<String> sentences = [
    'I am ready to start my day.',
    'Today is a fresh start.',
    'I choose to rise and shine.',
    'Small steps lead to big changes.',
    'I am awake, focused and ready.',
    'Every morning is a new chance.',
    'I will make today count.',
    'Good things come to those who get up.',
    'I have the energy to do great things.',
    'Progress begins with getting out of bed.',
    'I am stronger than my snooze button.',
    'Today I will do my best.',
    'A positive mind starts a positive day.',
    'I am grateful for this new morning.',
    'Discipline is choosing what matters most.',
    'I can handle whatever today brings.',
    'The best time to start is now.',
    'I wake up with purpose and a plan.',
    'Courage is getting up when it is hard.',
    'My goals are waiting for me.',
    'Let us make this a productive morning.',
    'I am proud of the effort I put in.',
    'Hard work today builds tomorrow.',
    'Breathe in, stand up and begin.',
    'I am open to learning something new today.',
  ];

  static String pick([Random? random]) =>
      sentences[(random ?? Random()).nextInt(sentences.length)];
}
