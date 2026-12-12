import 'package:flutter/material.dart';

import 'text_challenge.dart';

/// Shows a sentence and an input field. [onSolved] is called only on an exact match;
/// a wrong attempt just shows an error (the alarm keeps ringing natively).
class TextChallengeView extends StatefulWidget {
  const TextChallengeView({super.key, required this.challenge, required this.onSolved});

  final TextChallenge challenge;
  final VoidCallback onSolved;

  @override
  State<TextChallengeView> createState() => _TextChallengeViewState();
}

class _TextChallengeViewState extends State<TextChallengeView> {
  final _controller = TextEditingController();
  String? _error;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _submit() {
    if (widget.challenge.verify(_controller.text)) {
      widget.onSolved();
    } else {
      setState(() => _error =
          'That does not match. Check capitalization, spaces and punctuation.');
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('Type this sentence exactly to stop the alarm',
            textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleSmall),
        const SizedBox(height: 12),
        Semantics(
          label: 'Sentence to type: ${widget.challenge.sentence}',
          child: Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHigh,
              borderRadius: BorderRadius.circular(16),
            ),
            child: ExcludeSemantics(
              child: Text(
                widget.challenge.sentence,
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ),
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
            if (_error != null) setState(() => _error = null);
          },
          decoration: InputDecoration(
            labelText: 'Type the sentence here',
            border: const OutlineInputBorder(),
            errorText: _error,
            errorMaxLines: 3,
          ),
        ),
        const SizedBox(height: 12),
        FilledButton(onPressed: _submit, child: const Text('Check')),
      ],
    );
  }
}
