
import { defineConfig } from 'vitepress'
import manifest from '../manifest.json'

interface Section {
  id: string
  title: string
  icon: string
  files: string[]
}

const sections = (manifest as { sections: Section[] }).sections

const siteDescription =
  "Documentation for SSMP — installation guides, configuration, modules, features and developer resources."

export default defineConfig({
  title: "SSMP Docs",

  base: '/wiki/',
  outDir: '../wiki',
  titleTemplate: ':title | SSMP Docs',

  description: siteDescription,
  lang: 'en-US',

  head: [
    // Favicon
    [
      'link',
      {
        rel: 'icon',
        type: 'image/png',
        href: '/wiki/logo.png'
      }
    ],

    // Browser appearance
    [
      'meta',
      {
        name: 'theme-color',
        content: '#000000'
      }
    ],

    // Search engine metadata
    [
      'meta',
      {
        name: 'robots',
        content: 'index, follow'
      }
    ],
    [
      'meta',
      {
        name: 'keywords',
        content: 'SSMP, Minecraft, Paper, Minecraft plugin, documentation, server management, plugin development'
      }
    ],

    // Open Graph — Discord, Facebook, WhatsApp, etc.
    ['meta', { property: 'og:type', content: 'website' }],
    ['meta', { property: 'og:site_name', content: 'SSMP Docs' }],
    ['meta', { property: 'og:title', content: 'SSMP Docs' }],
    ['meta', { property: 'og:description', content: siteDescription }],
    ['meta', { property: 'og:locale', content: 'en_US' }],

    // Twitter / X
    [
      'meta',
      {
        name: 'twitter:card',
        content: 'summary'
      }
    ],
    [
      'meta',
      {
        name: 'twitter:title',
        content: 'SSMP Docs'
      }
    ],
    [
      'meta',
      {
        name: 'twitter:description',
        content: siteDescription
      }
    ]
  ],

  themeConfig: {
    siteTitle: 'SSMP Docs',

    nav: [
      { text: 'Home', link: '/' },
      { text: 'Getting Started', link: '/getting-started/welcome' },
      { text: 'Modules', link: '/modules/configuration' }
    ],

    sidebar: sections.map(section => ({
      text: section.title,
      collapsed: false,
      items: section.files.map(file => ({
        text: file
          .split('/')
          .pop()!
          .replace(/\.md$/, '')
          .replace(/[_-]/g, ' ')
          .replace(/\b\w/g, char => char.toUpperCase()),

        link: '/' + file.replace(/\.md$/, '')
      }))
    })),

    socialLinks: [
      {
        icon: 'github',
        link: 'https://github.com/SiddharthC0/siddys-simple-plugin'
      }
    ],

    search: {
      provider: 'local'
    }
  }
})
