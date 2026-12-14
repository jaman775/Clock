import 'package:flutter/material.dart';

import 'text_challenge.dart';

/// Shows a sentence and an input field. [onSolved] is called only when every word matches
/// (capitalization and punctuation are ignored). A wrong attempt highlights the wrong words;
/// the alarm keeps ringing natively.
class TextChallengeView extends StatefulWidget {
  const TextChallengeView({super.key, required this.challenge, required this.onSolved});

  final TextChallenge challenge;
  final VoidCallback onSolved;

  @override
  State<TextChallengeView> createState() => _TextChallengeViewState();
}

class _TextChallengeViewState extends State<TextChallengeView> {
  final _controller = TextEditingController();
  ChallengeResult? _result;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _submit() {
    final result = widget.challenge.check(_controller.text);
    if (result.passed) {
      widget.onSolved();
    } else {
      setState(() => _result = result);
    }
  }

  Widget _sentence(BuildContext context) {
    final theme = Theme.of(context);
    final style = theme.textTheme.titleLarge!;
    final result = _result;
    if (result == null) {
      return Text(widget.challenge.sentence, textAlign: TextAlign.center, style: style);
    }
    final bad = theme.colorScheme.error;
    return Text.rich(
      TextSpan(children: [
        for (final w in result.words) ...[
          TextSpan(
            text: w.expected,
            style: w.status == WordStatus.correct
                ? style.copyWith(color: Colors.greenAccent.shade400)
                : style.copyWith(
                    color: bad,
                    fontWeight: FontWeight.bold,
                    decoration: TextDecoration.underline,
                    decorationColor: bad,
                  ),
          ),
          TextSpan(text: ' ', style: style),
        ],
      ]),
      textAlign: TextAlign.center,
    );
  }

  List<Widget> _problems(BuildContext context, ChallengeResult result) {
    final style = Theme.of(context).textTheme.bodyMedium;
    final lines = <String>[
      for (final w in result.words)
        if (w.status == WordStatus.wrong)
          'You typed "${w.typed}" but the word is "${normalizeWord(w.expected)}"'
        else if (w.status == WordStatus.missing)
          'Missing word: "${normalizeWord(w.expected)}"',
      for (final e in result.extraWords) 'Extra word: "$e"',
    ];
    return [
      Semantics(
        liveRegion: true,
        child: Text(
          result.problemCount == 1 ? '1 word needs fixing:' : '${result.problemCount} words need fixing:',
          style: style?.copyWith(color: Theme.of(context).colorScheme.error, fontWeight: FontWeight.bold),
        ),
      ),
      for (final l in lines) Text('• $l', style: style),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final result = _result;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('Type this sentence to stop the alarm',
            textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleSmall),
        Text('Capital letters and punctuation do not matter',
            textAlign: TextAlign.center, style: Theme.of(context).textTheme.bodySmall),
        const SizedBox(height: 12),
        Semantics(
          label: 'Sentence to type: ${widget.challenge.sentence}',
          child: Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHigh,
              borderRadius: BorderRadius.circular(16),
            ),
            child: ExcludeSemantics(child: _sentence(context)),
          ),
        ),
        const SizedBox(height: 12),
        TextField(
          controller: _controller,
          autocorrect: false,
          enableSuggestions: false,
          textCapitalization: TextCapitalization.none,
          textInputAction: TextInputAction.done,
          onSubmitted: (_) => _submit(),
          onChanged: (_) {
            if (_result != null) setState(() => _result = null);
          },
          decoration: const InputDecoration(
            labelText: 'Type the sentence here',
            border: OutlineInputBorder(),
          ),
        ),
        if (result != null) ...[
          const SizedBox(height: 8),
          ..._problems(context, result),
        ],
        const SizedBox(height: 12),
        FilledButton(onPressed: _submit, child: const Text('Check')),
      ],
    );
  }
}
