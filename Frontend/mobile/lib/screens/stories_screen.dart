import 'package:flutter/material.dart';
import '../models/story.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/avatar_badge.dart';

class StoriesScreen extends StatefulWidget {
  final ApiService api;
  const StoriesScreen({super.key, required this.api});
  @override
  State<StoriesScreen> createState() => _StoriesScreenState();
}

class _StoriesScreenState extends State<StoriesScreen> {
  List<StoryItem> _stories = [];
  List<StoryItem> _mine = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final results = await Future.wait([
        widget.api.getStories(),
        widget.api.getMyStories(),
      ]);
      if (mounted) {
        setState(() {
          _stories = results[0];
          _mine = results[1];
        });
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('$e')));
      }
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _createStory() async {
    final controller = TextEditingController();
    final text = await showDialog<String>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Create a text story'),
        content: TextField(
          controller: controller,
          maxLength: 700,
          maxLines: 4,
          decoration: const InputDecoration(
            hintText: 'What would you like to share?',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () =>
                Navigator.pop(dialogContext, controller.text.trim()),
            child: const Text('Post'),
          ),
        ],
      ),
    );
    controller.dispose();
    if (text == null || text.isEmpty) return;
    try {
      await widget.api.createTextStory(text);
      await _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('$e')));
      }
    }
  }

  Future<void> _view(StoryItem story) async {
    if (story.viewed) return;
    try {
      await widget.api.markStoryViewed(story.id);
      if (mounted) {
        setState(() {
          _stories = _stories
              .map((item) => item.id == story.id
                  ? StoryItem(
                      id: item.id,
                      authorId: item.authorId,
                      authorName: item.authorName,
                      authorUsername: item.authorUsername,
                      authorAvatarUrl: item.authorAvatarUrl,
                      mediaType: item.mediaType,
                      mediaUrl: item.mediaUrl,
                      caption: item.caption,
                      privacy: item.privacy,
                      createdAt: item.createdAt,
                      expiresAt: item.expiresAt,
                      viewerCount: item.viewerCount,
                      viewed: true,
                    )
                  : item)
              .toList();
        });
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('$e')));
      }
    }
  }

  Widget _storyTile(StoryItem story) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;
    final subtitle = story.caption.isEmpty
        ? (story.mediaUrl == null ? 'Text story' : 'Photo or video story')
        : story.caption;

    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: ListTile(
        contentPadding:
            const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
        leading: Container(
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            gradient: story.viewed
                ? null
                : ConnectlyTheme.brandGradient(cs.primary),
            border: story.viewed
                ? Border.all(
                    color: cs.outlineVariant,
                    width: 2,
                  )
                : null,
          ),
          padding: const EdgeInsets.all(2.5),
          child: AvatarBadge(name: story.authorName, radius: 22),
        ),
        title: Text(
          story.authorName,
          style: theme.textTheme.titleSmall?.copyWith(
            fontWeight: story.viewed ? FontWeight.w500 : FontWeight.w700,
          ),
        ),
        subtitle: Text(
          subtitle,
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
          style: theme.textTheme.bodySmall,
        ),
        trailing: story.viewed
            ? Text('Viewed', style: theme.textTheme.labelMedium)
            : Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                decoration: BoxDecoration(
                  color: cs.primary.withValues(alpha: 0.15),
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Text(
                  'New',
                  style: TextStyle(
                    color: cs.primary,
                    fontSize: 11,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
        onTap: () => _view(story),
      ),
    );
  }

  Widget _sectionHeader(String title) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 10, top: 4),
      child: Text(title, style: Theme.of(context).textTheme.titleMedium),
    );
  }

  Widget _emptyHint(String text) {
    final cs = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 12),
      child: Text(
        text,
        style: Theme.of(context).textTheme.bodySmall?.copyWith(
              color: cs.onSurface.withValues(alpha: 0.5),
            ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Stories'),
        actions: [
          IconButton(
            onPressed: () {
              setState(() => _loading = true);
              _load();
            },
            icon: const Icon(Icons.refresh_rounded),
            tooltip: 'Refresh',
          ),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _createStory,
        icon: const Icon(Icons.add_rounded),
        label: const Text('New story'),
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 88),
                children: [
                  _sectionHeader('Your stories'),
                  if (_mine.isEmpty)
                    _emptyHint('You have not posted a story yet.')
                  else
                    ..._mine.map(_storyTile),
                  const SizedBox(height: 16),
                  _sectionHeader('Recent stories'),
                  if (_stories.isEmpty)
                    _emptyHint('No stories from your contacts yet.')
                  else
                    ..._stories.map(_storyTile),
                ],
              ),
            ),
    );
  }
}
