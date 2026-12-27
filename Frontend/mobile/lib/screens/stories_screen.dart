import 'package:flutter/material.dart';
import '../models/story.dart';
import '../services/api_service.dart';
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
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    try {
      final results = await Future.wait([widget.api.getStories(), widget.api.getMyStories()]);
      if (mounted) setState(() { _stories = results[0]; _mine = results[1]; });
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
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
          controller: controller, maxLength: 700, maxLines: 4,
          decoration: const InputDecoration(hintText: 'What would you like to share?'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(dialogContext), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(dialogContext, controller.text.trim()), child: const Text('Post')),
        ],
      ),
    );
    controller.dispose();
    if (text == null || text.isEmpty) return;
    try {
      await widget.api.createTextStory(text);
      await _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
    }
  }

  Future<void> _view(StoryItem story) async {
    if (story.viewed) return;
    try {
      await widget.api.markStoryViewed(story.id);
      if (mounted) setState(() {
        _stories = _stories.map((item) => item.id == story.id
          ? StoryItem(
              id: item.id, authorId: item.authorId, authorName: item.authorName,
              authorUsername: item.authorUsername, authorAvatarUrl: item.authorAvatarUrl,
              mediaType: item.mediaType, mediaUrl: item.mediaUrl, caption: item.caption,
              privacy: item.privacy, createdAt: item.createdAt, expiresAt: item.expiresAt,
              viewerCount: item.viewerCount, viewed: true,
            ) : item).toList();
      });
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
    }
  }

  Widget _storyTile(StoryItem story) => Card(
    margin: const EdgeInsets.only(bottom: 10),
    child: ListTile(
      leading: AvatarBadge(name: story.authorName),
      title: Text(story.authorName),
      subtitle: Text(story.caption.isEmpty ? (story.mediaUrl == null ? 'Story' : 'Photo or video story') : story.caption,
        maxLines: 2, overflow: TextOverflow.ellipsis),
      trailing: Text(story.viewed ? 'Viewed' : 'New'),
      onTap: () => _view(story),
    ),
  );

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Status'), actions: [
      IconButton(onPressed: _load, icon: const Icon(Icons.refresh)),
    ]),
    floatingActionButton: FloatingActionButton(
      onPressed: _createStory, child: const Icon(Icons.add),
    ),
    body: _loading
      ? const Center(child: CircularProgressIndicator())
      : RefreshIndicator(
          onRefresh: _load,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text('Your stories', style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 8),
              if (_mine.isEmpty) const Text('You have not posted a story yet.'),
              ..._mine.map(_storyTile),
              const SizedBox(height: 18),
              Text('Recent stories', style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 8),
              if (_stories.isEmpty) const Text('No stories from your contacts yet.'),
              ..._stories.map(_storyTile),
            ],
          ),
        ),
  );
}