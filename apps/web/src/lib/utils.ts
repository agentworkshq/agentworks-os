import { createCn } from 'cn/config'

// The theme's own text sizes and shadows are registered so that merging classes does not mistake
// them for colors.
export const cn = createCn({
  extend: {
    classGroups: {
      'font-size': [
        {
          text: [
            'headline-xl',
            'headline-xl-mobile',
            'headline-lg',
            'headline-lg-mobile',
            'headline-md',
            'headline-sm',
            'body-lg',
            'body-md',
            'body-sm',
            'label-md',
            'label-sm',
            'caption',
          ],
        },
      ],
      shadow: [{ shadow: ['card', 'popover', 'modal'] }],
    },
  },
})
